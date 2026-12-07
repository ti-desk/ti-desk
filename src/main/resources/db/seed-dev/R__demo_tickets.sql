-- Datos de demostración del primer parcial (Release v0.5.0). SOLO PARA DESARROLLO Y DEMO.
--
-- Igual que R__datos_semilla_usuarios.sql, vive en db/seed-dev y solo se aplica con el
-- perfil "dev". Flyway aplica las repetibles en orden alfabético de su descripción:
-- "demo tickets" va después de "datos semilla usuarios", así que los usuarios demo ya existen.
--
-- Contenido:
--   * 3 usuarios más (un técnico de redes, una docente y un alumno) con la misma contraseña
--     que los usuarios demo; no se agrega ningún secreto nuevo.
--   * 10 activos de inventario.
--   * 19 tickets que cubren los 7 estados, las 4 prioridades, tickets vencidos, en riesgo,
--     reabiertos y cancelados, con su historial y sus comentarios (públicos e internos).
--
-- Las fechas son relativas al momento de carga (now()), para que en la demo haya tickets
-- vencidos y en riesgo de verdad. La fecha límite del SLA se calcula igual que CalculadoraSla
-- (creado_en + horas_resolucion de politica_sla) y las marcas de vencido / en riesgo con la
-- misma regla (80 % del tiempo consumido). El folio sale de folio_secuencia, igual que
-- GeneradorFolio, así que los tickets que se creen en la demo siguen el consecutivo.
--
-- Solo se carga una vez: si ya existe el activo UTM-LAP-0001 no hace nada. Para recargar la
-- demo desde cero: docker compose down -v && docker compose up -d, y arrancar con el perfil dev.

-- ---------------------------------------------------------------------------------------
-- Usuarios adicionales (mismo hash que el usuario demo).
-- ---------------------------------------------------------------------------------------
INSERT INTO usuario (nombre, email, password_hash, rol, area)
SELECT nuevo.nombre, nuevo.email, base.password_hash, nuevo.rol, nuevo.area
FROM (VALUES
        ('Ramiro Cruz Santiago', 'redes.tecnico@unistmo.edu.mx', 'TECNICO', 'Departamento de TI'),
        ('Laura Méndez Ruiz',    'docente.prueba@unistmo.edu.mx', 'USUARIO', 'Instituto de Física y Matemáticas'),
        ('Carlos Ortiz López',   'alumno.prueba@unistmo.edu.mx',  'USUARIO', 'Ingeniería en Computación')
     ) AS nuevo (nombre, email, rol, area)
CROSS JOIN (SELECT password_hash FROM usuario WHERE email = 'usuario.demo@unistmo.edu.mx') AS base
ON CONFLICT (email) DO NOTHING;

-- ---------------------------------------------------------------------------------------
-- Funciones auxiliares temporales (pg_temp: desaparecen al cerrar la conexión).
-- ---------------------------------------------------------------------------------------

-- Crea un ticket y recorre sus cambios de estado validando la máquina de estados (RF-08).
-- Cada paso es 'ESTADO|actor|horas_desde_creacion|motivo', con actor:
--   S = solicitante, T = técnico del ticket, A = administrador demo.
CREATE OR REPLACE FUNCTION pg_temp.demo_ticket(
        p_titulo TEXT, p_descripcion TEXT, p_categoria TEXT, p_prioridad TEXT,
        p_solicitante TEXT, p_tecnico TEXT, p_activo TEXT,
        p_edad_horas NUMERIC, p_pasos TEXT[] DEFAULT '{}')
RETURNS BIGINT AS $$
DECLARE
    v_ahora       TIMESTAMPTZ := now();
    v_creado      TIMESTAMPTZ := now() - p_edad_horas * INTERVAL '1 hour';
    v_limite      TIMESTAMPTZ;
    v_anio        INT;
    v_numero      INT;
    v_id          BIGINT;
    v_solicitante BIGINT;
    v_tecnico     BIGINT;
    v_admin       BIGINT;
    v_estado      TEXT := 'ABIERTO';
    v_nuevo       TEXT;
    v_actor       BIGINT;
    v_fecha       TIMESTAMPTZ;
    v_anterior    TIMESTAMPTZ := v_creado;
    v_fin         TIMESTAMPTZ;
    v_vencido     BOOLEAN;
    v_riesgo      BOOLEAN := FALSE;
    v_paso        TEXT;
BEGIN
    SELECT id INTO STRICT v_solicitante FROM usuario WHERE email = p_solicitante;
    SELECT id INTO STRICT v_admin FROM usuario WHERE email = 'admin.demo@unistmo.edu.mx';
    IF p_tecnico IS NOT NULL THEN
        SELECT id INTO STRICT v_tecnico FROM usuario WHERE email = p_tecnico AND rol = 'TECNICO';
    END IF;

    SELECT v_creado + horas_resolucion * INTERVAL '1 hour' INTO STRICT v_limite
    FROM politica_sla WHERE prioridad = p_prioridad;

    v_anio := EXTRACT(YEAR FROM v_creado AT TIME ZONE 'UTC');
    INSERT INTO folio_secuencia (anio, ultimo) VALUES (v_anio, 1)
    ON CONFLICT (anio) DO UPDATE SET ultimo = folio_secuencia.ultimo + 1
    RETURNING ultimo INTO v_numero;

    INSERT INTO ticket (folio, titulo, descripcion, categoria, prioridad, estado,
                        solicitante_id, activo_id, creado_en, fecha_limite_sla)
    VALUES ('TID-' || lpad(v_anio::TEXT, 4, '0') || '-' || lpad(v_numero::TEXT, 5, '0'),
            p_titulo, p_descripcion, p_categoria, p_prioridad, 'ABIERTO', v_solicitante,
            (SELECT id FROM activo WHERE etiqueta_inventario = p_activo), v_creado, v_limite)
    RETURNING id INTO v_id;

    INSERT INTO historial_estado (ticket_id, usuario_id, estado_anterior, estado_nuevo, fecha)
    VALUES (v_id, v_solicitante, NULL, 'ABIERTO', v_creado);

    FOREACH v_paso IN ARRAY p_pasos LOOP
        v_nuevo := split_part(v_paso, '|', 1);
        v_fecha := v_creado + split_part(v_paso, '|', 3)::NUMERIC * INTERVAL '1 hour';
        v_actor := CASE split_part(v_paso, '|', 2)
                       WHEN 'S' THEN v_solicitante
                       WHEN 'T' THEN v_tecnico
                       WHEN 'A' THEN v_admin
                   END;

        IF NOT (v_estado, v_nuevo) IN (('ABIERTO', 'ASIGNADO'), ('ABIERTO', 'CANCELADO'),
                ('ASIGNADO', 'EN_PROCESO'), ('ASIGNADO', 'CANCELADO'),
                ('EN_PROCESO', 'EN_ESPERA'), ('EN_PROCESO', 'RESUELTO'),
                ('EN_ESPERA', 'EN_PROCESO'), ('RESUELTO', 'CERRADO'), ('RESUELTO', 'EN_PROCESO')) THEN
            RAISE EXCEPTION 'Semilla demo: transición % -> % no permitida en "%"', v_estado, v_nuevo, p_titulo;
        END IF;
        IF v_actor IS NULL OR v_fecha <= v_anterior OR v_fecha >= v_ahora THEN
            RAISE EXCEPTION 'Semilla demo: paso "%" inválido en "%"', v_paso, p_titulo;
        END IF;

        UPDATE ticket SET
            estado      = v_nuevo,
            tecnico_id  = CASE WHEN v_nuevo = 'ASIGNADO' THEN v_tecnico ELSE tecnico_id END,
            asignado_en = CASE WHEN v_nuevo = 'ASIGNADO' THEN v_fecha ELSE asignado_en END,
            resuelto_en = CASE WHEN v_nuevo = 'RESUELTO' THEN v_fecha
                               WHEN v_nuevo = 'EN_PROCESO' AND v_estado = 'RESUELTO' THEN NULL
                               ELSE resuelto_en END,
            cerrado_en  = CASE WHEN v_nuevo = 'CERRADO' THEN v_fecha ELSE cerrado_en END
        WHERE id = v_id;

        INSERT INTO historial_estado (ticket_id, usuario_id, estado_anterior, estado_nuevo, fecha, motivo)
        VALUES (v_id, v_actor, v_estado, v_nuevo, v_fecha, NULLIF(split_part(v_paso, '|', 4), ''));

        IF v_nuevo IN ('RESUELTO', 'CANCELADO') THEN
            v_fin := v_fecha;
        ELSIF v_nuevo = 'EN_PROCESO' THEN
            v_fin := NULL;  -- reabierto: el reloj del SLA sigue corriendo
        END IF;
        v_estado := v_nuevo;
        v_anterior := v_fecha;
    END LOOP;

    -- Marcas del SLA con la regla de CalculadoraSla. Un ticket terminado conserva la marca
    -- de vencido si se pasó de su fecha límite mientras estaba abierto (así lo deja el job).
    IF v_estado IN ('RESUELTO', 'CERRADO', 'CANCELADO') THEN
        v_vencido := v_fin > v_limite;
    ELSE
        v_vencido := v_ahora > v_limite;
        v_riesgo  := NOT v_vencido AND (v_ahora - v_creado) >= (v_limite - v_creado) * 0.8;
    END IF;

    UPDATE ticket SET sla_vencido = v_vencido, sla_en_riesgo = v_riesgo WHERE id = v_id;
    RETURN v_id;
END;
$$ LANGUAGE plpgsql;

-- Agrega un comentario. El primero público de un técnico o administrador marca la primera
-- respuesta del SLA; los internos no cuentan (igual que ComentarioService, O-01).
CREATE OR REPLACE FUNCTION pg_temp.demo_comentario(
        p_ticket BIGINT, p_autor TEXT, p_horas NUMERIC, p_interno BOOLEAN, p_texto TEXT)
RETURNS VOID AS $$
DECLARE
    v_autor  BIGINT;
    v_rol    TEXT;
    v_fecha  TIMESTAMPTZ;
BEGIN
    SELECT id, rol INTO STRICT v_autor, v_rol FROM usuario WHERE email = p_autor;
    SELECT creado_en + p_horas * INTERVAL '1 hour' INTO STRICT v_fecha FROM ticket WHERE id = p_ticket;
    IF p_interno AND v_rol = 'USUARIO' THEN
        RAISE EXCEPTION 'Semilla demo: un USUARIO no puede escribir comentarios internos';
    END IF;

    INSERT INTO comentario (ticket_id, autor_id, texto, interno, creado_en)
    VALUES (p_ticket, v_autor, p_texto, p_interno, v_fecha);

    IF v_rol <> 'USUARIO' AND NOT p_interno THEN
        UPDATE ticket SET primera_respuesta_en = v_fecha
        WHERE id = p_ticket AND (primera_respuesta_en IS NULL OR primera_respuesta_en > v_fecha);
    END IF;
END;
$$ LANGUAGE plpgsql;

-- ---------------------------------------------------------------------------------------
-- Activos y tickets (una sola vez).
-- ---------------------------------------------------------------------------------------
DO $$
DECLARE
    t BIGINT;
    -- Usuarios
    adm CONSTANT TEXT := 'admin.demo@unistmo.edu.mx';
    tec CONSTANT TEXT := 'tecnico.demo@unistmo.edu.mx';
    red CONSTANT TEXT := 'redes.tecnico@unistmo.edu.mx';
    usu CONSTANT TEXT := 'usuario.demo@unistmo.edu.mx';
    doc CONSTANT TEXT := 'docente.prueba@unistmo.edu.mx';
    alu CONSTANT TEXT := 'alumno.prueba@unistmo.edu.mx';
BEGIN
    IF EXISTS (SELECT 1 FROM activo WHERE etiqueta_inventario = 'UTM-LAP-0001') THEN
        RAISE NOTICE 'Semilla demo ya cargada; no se hace nada.';
        RETURN;
    END IF;

    INSERT INTO activo (etiqueta_inventario, tipo, marca, modelo, numero_serie, ubicacion,
                        estado, fecha_adquisicion, responsable_id)
    VALUES
        ('UTM-LAP-0001', 'LAPTOP',       'Dell',     'Latitude 5440',     'DL5440-7H2K9', 'Instituto de Física y Matemáticas, cubículo 12', 'ACTIVO', DATE '2024-02-15', (SELECT id FROM usuario WHERE email = doc)),
        ('UTM-LAP-0002', 'LAPTOP',       'Lenovo',   'ThinkPad E14',      'LNE14-PF3XQ8', 'Departamento de TI',                             'ACTIVO', DATE '2023-08-30', (SELECT id FROM usuario WHERE email = tec)),
        ('UTM-ESC-0001', 'ESCRITORIO',   'HP',       'ProDesk 400 G9',    'HP400-MXL4021', 'Laboratorio de Cómputo 1',                      'ACTIVO', DATE '2023-01-20', (SELECT id FROM usuario WHERE email = tec)),
        ('UTM-ESC-0002', 'ESCRITORIO',   'HP',       'ProDesk 400 G9',    'HP400-MXL4022', 'Laboratorio de Cómputo 1',                      'ACTIVO', DATE '2023-01-20', (SELECT id FROM usuario WHERE email = tec)),
        ('UTM-IMP-0001', 'IMPRESORA',    'Brother',  'HL-L5100DN',        'BRL5100-U6342', 'Servicios Escolares',                           'ACTIVO', DATE '2022-06-10', (SELECT id FROM usuario WHERE email = adm)),
        ('UTM-IMP-0002', 'IMPRESORA',    'Epson',    'EcoTank L6270',     'EPL6270-X8T1',  'Biblioteca, planta baja',                       'BAJA',   DATE '2019-03-05', (SELECT id FROM usuario WHERE email = adm)),
        ('UTM-SWI-0001', 'SWITCH',       'Cisco',    'Catalyst 1000-24T', 'FOC2431Z0AB',   'Site del Edificio de Computación',              'ACTIVO', DATE '2022-11-18', (SELECT id FROM usuario WHERE email = red)),
        ('UTM-AP-0001',  'ACCESS_POINT', 'Ubiquiti', 'UniFi U6 Lite',     'UBU6L-24A1F0',  'Biblioteca, sala de lectura',                   'ACTIVO', DATE '2024-05-02', (SELECT id FROM usuario WHERE email = red)),
        ('UTM-AP-0002',  'ACCESS_POINT', 'Ubiquiti', 'UniFi U6 Lite',     'UBU6L-24A1F7',  'Cafetería',                                     'ACTIVO', DATE '2024-05-02', (SELECT id FROM usuario WHERE email = red)),
        ('UTM-PRO-0001', 'PROYECTOR',    'Epson',    'PowerLite X49',     'EPX49-W2K7L',   'Edificio de Computación, aula 5',               'ACTIVO', DATE '2021-09-14', (SELECT id FROM usuario WHERE email = tec));

    -- ===== ABIERTO =====================================================================
    t := pg_temp.demo_ticket('Sin internet en el Laboratorio de Cómputo 1',
        'Ninguna computadora del laboratorio tiene red. Hay clase a las 12:00.',
        'RED', 'CRITICA', doc, NULL, 'UTM-SWI-0001', 0.3);

    t := pg_temp.demo_ticket('No puedo entrar al correo institucional',
        'Al iniciar sesión me dice que la contraseña es incorrecta, pero no la he cambiado.',
        'CORREO', 'ALTA', alu, NULL, NULL, 3);

    t := pg_temp.demo_ticket('Instalar MATLAB en la laptop del cubículo 12',
        'Necesito MATLAB R2024b para el curso de Métodos Numéricos del próximo lunes.',
        'SOFTWARE', 'MEDIA', doc, NULL, 'UTM-LAP-0001', 40);  -- en riesgo (83 %)

    t := pg_temp.demo_ticket('Solicitar acceso a la carpeta compartida de Servicios Escolares',
        'Me cambiaron de área y necesito permisos de lectura en la carpeta de constancias.',
        'ACCESOS', 'BAJA', usu, NULL, NULL, 80);  -- vencido sin técnico

    -- ===== ASIGNADO ====================================================================
    t := pg_temp.demo_ticket('La impresora de Servicios Escolares atasca hojas',
        'Cada tres o cuatro impresiones se atora el papel en la bandeja 2.',
        'EQUIPO', 'ALTA', usu, tec, 'UTM-IMP-0001', 6,
        ARRAY['ASIGNADO|A|1|Asignado al técnico de guardia']);

    t := pg_temp.demo_ticket('Access point de la biblioteca sin señal',
        'Desde la mañana no aparece la red UTM-Biblioteca en la sala de lectura.',
        'RED', 'CRITICA', alu, red, 'UTM-AP-0001', 3.5,
        ARRAY['ASIGNADO|T|0.2|']);  -- en riesgo (87 %)

    -- ===== EN_PROCESO ==================================================================
    t := pg_temp.demo_ticket('El proyector del aula 5 no enciende',
        'Prende el foco naranja pero no proyecta nada. Lo uso en Estructuras de Datos.',
        'EQUIPO', 'MEDIA', doc, tec, 'UTM-PRO-0001', 10,
        ARRAY['ASIGNADO|T|1|', 'EN_PROCESO|T|2|Voy a revisar la lámpara']);
    PERFORM pg_temp.demo_comentario(t, tec, 2.5, FALSE, 'Ya revisé el equipo: la lámpara llegó al fin de su vida útil. Pedí una de repuesto.');
    PERFORM pg_temp.demo_comentario(t, tec, 2.6, TRUE,  'Lámpara ELPLP97 en almacén: quedan 2. Registrar el consumo en el inventario.');
    PERFORM pg_temp.demo_comentario(t, doc, 4,   FALSE, 'Gracias. Mientras tanto, ¿me pueden prestar un proyector portátil?');

    t := pg_temp.demo_ticket('Lentitud en la red del Edificio de Computación',
        'Las páginas tardan mucho en cargar en todo el edificio desde ayer.',
        'RED', 'ALTA', doc, red, 'UTM-SWI-0001', 30,
        ARRAY['ASIGNADO|A|2|Lo atiende el técnico de redes', 'EN_PROCESO|T|5|']);  -- vencido
    PERFORM pg_temp.demo_comentario(t, red, 6, TRUE,  'El puerto 24 del switch tiene muchas colisiones. Sospecho de un bucle en el aula 3.');
    PERFORM pg_temp.demo_comentario(t, red, 20, FALSE, 'Seguimos revisando el cableado del aula 3; mañana cambiamos el patch cord.');

    t := pg_temp.demo_ticket('Caída del sistema de inscripciones',
        'El portal de inscripciones muestra error 502 desde hace unos minutos.',
        'SOFTWARE', 'CRITICA', usu, tec, NULL, 1,
        ARRAY['ASIGNADO|T|0.1|', 'EN_PROCESO|T|0.2|Reviso el servidor de aplicaciones']);
    PERFORM pg_temp.demo_comentario(t, tec, 0.3, FALSE, 'Estamos reiniciando el servicio, en unos minutos debe volver.');

    -- ===== EN_ESPERA ===================================================================
    t := pg_temp.demo_ticket('Mi computadora del laboratorio no reconoce memorias USB',
        'La PC 2 del laboratorio no detecta ninguna USB, las demás sí.',
        'EQUIPO', 'MEDIA', alu, tec, 'UTM-ESC-0002', 20,
        ARRAY['ASIGNADO|T|1|', 'EN_PROCESO|T|3|', 'EN_ESPERA|T|5|Espero que el alumno confirme si ya funciona']);
    PERFORM pg_temp.demo_comentario(t, tec, 4.5, FALSE, 'Reinstalé los controladores USB. ¿Puedes probar y confirmar si ya la reconoce?');

    t := pg_temp.demo_ticket('Cambio de contraseña del sistema de calificaciones',
        'Necesito restablecer mi contraseña del sistema de calificaciones.',
        'ACCESOS', 'BAJA', doc, tec, NULL, 60,
        ARRAY['ASIGNADO|A|4|', 'EN_PROCESO|T|8|', 'EN_ESPERA|T|10|Falta el oficio firmado por la jefatura']);  -- en riesgo (83 %)
    PERFORM pg_temp.demo_comentario(t, tec, 9.5, FALSE, 'Por seguridad necesitamos el oficio firmado por tu jefatura para restablecerla.');

    -- ===== RESUELTO ====================================================================
    t := pg_temp.demo_ticket('Configurar el correo institucional en el celular',
        'No logro agregar mi cuenta institucional a la app de correo del celular.',
        'CORREO', 'ALTA', alu, tec, NULL, 12,
        ARRAY['ASIGNADO|T|1|', 'EN_PROCESO|T|1.5|', 'RESUELTO|T|3|Se configuró con autenticación moderna']);
    PERFORM pg_temp.demo_comentario(t, tec, 2.8, FALSE, 'Listo: hay que usar la app de Outlook y el inicio de sesión moderno. Ya quedó configurada.');

    t := pg_temp.demo_ticket('Actualizar el antivirus de las PC del laboratorio',
        'El antivirus marca que la licencia venció en las 20 PC del laboratorio.',
        'SOFTWARE', 'MEDIA', usu, tec, 'UTM-ESC-0001', 50,
        ARRAY['ASIGNADO|A|3|', 'EN_PROCESO|T|6|', 'RESUELTO|T|30|Licencia renovada e instalada en las 20 PC']);

    -- Resuelto hace más de 5 días sin que el solicitante lo reabra: el cierre automático
    -- (RF-09) lo pasa a CERRADO en su primera corrida.
    t := pg_temp.demo_ticket('Instalar el software de estadística en el cubículo',
        'Necesito el software de estadística instalado en la laptop de mi cubículo.',
        'SOFTWARE', 'BAJA', doc, tec, 'UTM-LAP-0001', 192,
        ARRAY['ASIGNADO|A|2|', 'EN_PROCESO|T|4|', 'RESUELTO|T|40|Software instalado y licencia activada']);
    PERFORM pg_temp.demo_comentario(t, tec, 39, FALSE, 'Ya quedó instalado; avísame si algo no abre.');

    -- ===== CERRADO =====================================================================
    t := pg_temp.demo_ticket('Agregar la laptop nueva al dominio',
        'Me entregaron una laptop nueva y no puedo iniciar sesión con mi usuario.',
        'ACCESOS', 'BAJA', usu, tec, 'UTM-LAP-0002', 120,
        ARRAY['ASIGNADO|T|5|', 'EN_PROCESO|T|6|', 'RESUELTO|T|20|', 'CERRADO|S|30|Todo funciona, gracias']);
    PERFORM pg_temp.demo_comentario(t, tec, 19, FALSE, 'La laptop ya está en el dominio. Inicia sesión con tu usuario institucional.');
    PERFORM pg_temp.demo_comentario(t, usu, 29, FALSE, 'Ya entré sin problema. ¡Gracias!');

    t := pg_temp.demo_ticket('Falla eléctrica dejó sin red a Rectoría',
        'Después del apagón de la mañana no hay red en ninguna oficina de Rectoría.',
        'RED', 'CRITICA', doc, red, NULL, 48,
        ARRAY['ASIGNADO|A|0.2|Urgente: Rectoría', 'EN_PROCESO|T|0.5|', 'RESUELTO|T|6|Se reemplazó la fuente del switch', 'CERRADO|S|8|']);  -- resuelto tarde: vencido
    PERFORM pg_temp.demo_comentario(t, red, 0.6, TRUE, 'La fuente del switch de Rectoría se quemó con el apagón; no hay repuesto en el site.');

    -- ===== CANCELADO ===================================================================
    t := pg_temp.demo_ticket('Instalar Zoom en mi computadora',
        'Necesito Zoom para una reunión de academia.',
        'SOFTWARE', 'BAJA', alu, NULL, NULL, 24,
        ARRAY['CANCELADO|S|1|Ya lo instalé por mi cuenta']);

    t := pg_temp.demo_ticket('El access point de la cafetería se reinicia solo',
        'La red de la cafetería se cae cada media hora.',
        'RED', 'MEDIA', usu, red, 'UTM-AP-0002', 72,
        ARRAY['ASIGNADO|T|2|', 'CANCELADO|T|10|Duplicado de un reporte anterior; se atiende en el otro ticket']);

    -- ===== Reabierto (RESUELTO -> EN_PROCESO) ==========================================
    t := pg_temp.demo_ticket('La laptop se apaga sola al usar el cargador',
        'Con el cargador conectado se apaga a los pocos minutos.',
        'EQUIPO', 'MEDIA', doc, tec, 'UTM-LAP-0001', 26,
        ARRAY['ASIGNADO|T|1|', 'EN_PROCESO|T|2|', 'RESUELTO|T|6|Se actualizó el BIOS',
              'EN_PROCESO|S|20|Volvió a apagarse esta mañana']);
    PERFORM pg_temp.demo_comentario(t, tec, 5.5, FALSE, 'Actualicé el BIOS; era un problema conocido del modelo.');
    PERFORM pg_temp.demo_comentario(t, doc, 20,  FALSE, 'Hoy se volvió a apagar con el cargador conectado.');
    PERFORM pg_temp.demo_comentario(t, tec, 21,  TRUE,  'Probablemente sea el cargador. Pedir uno de 65 W al proveedor.');
END;
$$;
