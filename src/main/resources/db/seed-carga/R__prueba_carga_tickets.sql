-- Datos para la prueba de carga del Sprint 5 (TID-56). SOLO PARA LA PRUEBA DE CARGA.
--
-- Vive en db/seed-carga y solo se aplica con el perfil "carga" (ver application-carga.yml),
-- que también carga db/seed-dev. Flyway aplica las repetibles en orden alfabético de su
-- descripción: "prueba carga tickets" va después de "datos semilla usuarios" y de
-- "demo tickets", así que los usuarios y los activos demo ya existen.
--
-- Contenido:
--   * 20 usuarios (carga.usuario01..20) y 5 técnicos (carga.tecnico01..05) con la misma
--     contraseña que los usuarios demo, para que k6 inicie sesión con 20 usuarios distintos.
--   * 10 000 tickets repartidos entre los 7 estados, las 4 prioridades y las 6 categorías,
--     con su historial de estados y el comentario de primera respuesta.
--
-- Reglas que se respetan para que los datos sean coherentes con la aplicación:
--   * Folio TID-AAAA-NNNNN tomado de folio_secuencia (igual que GeneradorFolio).
--   * fecha_limite_sla = creado_en + horas_resolucion de politica_sla (igual que CalculadoraSla).
--   * Marcas de vencido y en riesgo (80 %) con la misma regla que CalculadoraSla.
--   * Solo transiciones permitidas por la máquina de estados (RF-08).
--   * Los RESUELTO llevan menos de 4 días resueltos, para que el cierre automático (RF-09)
--     no cierre miles de tickets ni mande miles de correos al arrancar.
--   * Solo se ligan activos en estado ACTIVO (CP-058: no se aceptan tickets de un activo de baja).
--
-- Los datos son deterministas (se calculan a partir del número de ticket, sin random()),
-- así que cada corrida de la prueba parte de la misma base.
--
-- Solo se carga una vez: si ya existe carga.usuario01 no hace nada. Para recargar desde cero:
-- docker compose down -v y volver a levantar con SPRING_PROFILES_ACTIVE=dev,carga.

DO $$
DECLARE
    v_total   CONSTANT INT := 10000;
    v_ahora   CONSTANT TIMESTAMPTZ := now();
    v_hash    TEXT;
    v_activos BIGINT[];
BEGIN
    IF EXISTS (SELECT 1 FROM usuario WHERE email = 'carga.usuario01@unistmo.edu.mx') THEN
        RAISE NOTICE 'Datos de carga ya cargados; no se hace nada.';
        RETURN;
    END IF;

    SELECT password_hash INTO STRICT v_hash
    FROM usuario WHERE email = 'usuario.demo@unistmo.edu.mx';

    -- -----------------------------------------------------------------------------------
    -- Usuarios de carga.
    -- -----------------------------------------------------------------------------------
    INSERT INTO usuario (nombre, email, password_hash, rol, area)
    SELECT 'Usuario Carga ' || lpad(n::TEXT, 2, '0'),
           'carga.usuario' || lpad(n::TEXT, 2, '0') || '@unistmo.edu.mx',
           v_hash, 'USUARIO',
           (ARRAY['Instituto de Tecnologías de la Información', 'Instituto de Física y Matemáticas',
                  'Ingeniería en Computación', 'Servicios Escolares'])[1 + n % 4]
    FROM generate_series(1, 20) AS n;

    INSERT INTO usuario (nombre, email, password_hash, rol, area)
    SELECT 'Técnico Carga ' || lpad(n::TEXT, 2, '0'),
           'carga.tecnico' || lpad(n::TEXT, 2, '0') || '@unistmo.edu.mx',
           v_hash, 'TECNICO', 'Departamento de TI'
    FROM generate_series(1, 5) AS n;

    SELECT array_agg(id ORDER BY id) INTO v_activos FROM activo WHERE estado = 'ACTIVO';

    -- -----------------------------------------------------------------------------------
    -- Tickets: primero se calculan en una tabla temporal y luego se insertan de golpe.
    -- -----------------------------------------------------------------------------------
    CREATE TEMP TABLE carga_base ON COMMIT DROP AS
    SELECT g,
           -- Estado: 15 % ABIERTO, 10 % ASIGNADO, 15 % EN_PROCESO, 5 % EN_ESPERA,
           -- 10 % RESUELTO, 40 % CERRADO y 5 % CANCELADO.
           CASE
               WHEN (g * 37) % 100 < 15 THEN 'ABIERTO'
               WHEN (g * 37) % 100 < 25 THEN 'ASIGNADO'
               WHEN (g * 37) % 100 < 40 THEN 'EN_PROCESO'
               WHEN (g * 37) % 100 < 45 THEN 'EN_ESPERA'
               WHEN (g * 37) % 100 < 55 THEN 'RESUELTO'
               WHEN (g * 37) % 100 < 95 THEN 'CERRADO'
               ELSE 'CANCELADO'
           END AS estado,
           -- Prioridad: 10 % CRÍTICA, 20 % ALTA, 40 % MEDIA y 30 % BAJA.
           CASE
               WHEN (g * 13) % 10 = 0 THEN 'CRITICA'
               WHEN (g * 13) % 10 < 3 THEN 'ALTA'
               WHEN (g * 13) % 10 < 7 THEN 'MEDIA'
               ELSE 'BAJA'
           END AS prioridad,
           (ARRAY['RED', 'CORREO', 'EQUIPO', 'SOFTWARE', 'ACCESOS', 'OTRO'])[1 + g % 6] AS categoria,
           'carga.usuario' || lpad((1 + (g - 1) % 20)::TEXT, 2, '0') || '@unistmo.edu.mx' AS solicitante,
           'carga.tecnico' || lpad((1 + (g - 1) % 5)::TEXT, 2, '0') || '@unistmo.edu.mx' AS tecnico,
           -- 60 % de los tickets ligados a un activo.
           CASE WHEN g % 5 < 3 AND cardinality(v_activos) > 0
                THEN v_activos[1 + (g * 7) % cardinality(v_activos)] END AS activo_id,
           -- Factor del tiempo de resolución respecto al SLA: de 0.3 a 1.5
           -- (los mayores a 1 terminan vencidos).
           0.3 + ((g * 17) % 13) / 10.0 AS factor,
           g * 7919 AS h
    FROM generate_series(1, v_total) AS g;

    CREATE TEMP TABLE carga_ticket ON COMMIT DROP AS
    WITH con_horas AS (
        SELECT b.*, p.horas_resolucion,
               b.factor * p.horas_resolucion AS horas_res   -- horas de creado a resuelto
        FROM carga_base b
        JOIN politica_sla p ON p.prioridad = b.prioridad
    ), con_creado AS (
        SELECT c.*,
               v_ahora - CASE
                   -- Abiertos: llevan del 5 % al 164 % de su SLA, así hay a tiempo,
                   -- en riesgo y vencidos en proporciones realistas.
                   WHEN estado IN ('ABIERTO', 'ASIGNADO', 'EN_PROCESO', 'EN_ESPERA')
                       THEN ((5 + h % 160) / 100.0) * horas_resolucion * INTERVAL '1 hour'
                   -- Resueltos: resueltos hace 1 a 96 horas.
                   WHEN estado = 'RESUELTO'
                       THEN (1 + h % 96 + horas_res) * INTERVAL '1 hour'
                   -- Cerrados y cancelados: de 10 a 180 días atrás.
                   ELSE (240 + h % 4080) * INTERVAL '1 hour'
               END AS creado_en
        FROM con_horas c
    )
    SELECT c.*,
           c.creado_en + c.horas_resolucion * INTERVAL '1 hour' AS fecha_limite_sla,
           -- Duración de referencia para colocar los cambios de estado.
           CASE WHEN estado IN ('RESUELTO', 'CERRADO') THEN horas_res * INTERVAL '1 hour'
                ELSE (v_ahora - c.creado_en) END AS tramo,
           NULL::TEXT AS folio
    FROM con_creado c;

    ALTER TABLE carga_ticket
        ADD COLUMN asignado_en          TIMESTAMPTZ,
        ADD COLUMN primera_respuesta_en TIMESTAMPTZ,
        ADD COLUMN en_espera_en         TIMESTAMPTZ,
        ADD COLUMN resuelto_en          TIMESTAMPTZ,
        ADD COLUMN cerrado_en           TIMESTAMPTZ,
        ADD COLUMN cancelado_en         TIMESTAMPTZ,
        ADD COLUMN sla_vencido          BOOLEAN,
        ADD COLUMN sla_en_riesgo        BOOLEAN;

    UPDATE carga_ticket SET
        asignado_en = CASE WHEN estado NOT IN ('ABIERTO', 'CANCELADO')
                           THEN creado_en + tramo * 0.1 END,
        primera_respuesta_en = CASE WHEN estado IN ('EN_PROCESO', 'EN_ESPERA', 'RESUELTO', 'CERRADO')
                                    THEN creado_en + tramo * 0.2 END,
        en_espera_en = CASE WHEN estado = 'EN_ESPERA' THEN creado_en + tramo * 0.3 END,
        resuelto_en  = CASE WHEN estado IN ('RESUELTO', 'CERRADO') THEN creado_en + tramo END,
        -- El cierre lo hace el job a los 5 días de resuelto (RF-09).
        cerrado_en   = CASE WHEN estado = 'CERRADO' THEN creado_en + tramo + INTERVAL '5 days' END,
        cancelado_en = CASE WHEN estado = 'CANCELADO' THEN creado_en + INTERVAL '2 hours' END;

    -- Marcas del SLA con la regla de CalculadoraSla. Un ticket terminado conserva la marca de
    -- vencido si se pasó de su fecha límite mientras estaba abierto.
    UPDATE carga_ticket SET
        sla_vencido = CASE
            WHEN estado IN ('RESUELTO', 'CERRADO') THEN resuelto_en > fecha_limite_sla
            WHEN estado = 'CANCELADO' THEN cancelado_en > fecha_limite_sla
            ELSE v_ahora > fecha_limite_sla
        END,
        sla_en_riesgo = estado IN ('ABIERTO', 'ASIGNADO', 'EN_PROCESO', 'EN_ESPERA')
            AND v_ahora <= fecha_limite_sla
            AND (v_ahora - creado_en) >= (fecha_limite_sla - creado_en) * 0.8;

    -- Folios: consecutivo por año a partir de folio_secuencia, en orden de creación.
    INSERT INTO folio_secuencia (anio, ultimo)
    SELECT DISTINCT EXTRACT(YEAR FROM creado_en AT TIME ZONE 'UTC')::INT, 0 FROM carga_ticket
    ON CONFLICT (anio) DO NOTHING;

    WITH numerados AS (
        SELECT t.g,
               EXTRACT(YEAR FROM t.creado_en AT TIME ZONE 'UTC')::INT AS anio,
               row_number() OVER (PARTITION BY EXTRACT(YEAR FROM t.creado_en AT TIME ZONE 'UTC')
                                  ORDER BY t.creado_en, t.g) AS n
        FROM carga_ticket t
    )
    UPDATE carga_ticket t
    SET folio = 'TID-' || lpad(n.anio::TEXT, 4, '0') || '-' || lpad((f.ultimo + n.n)::TEXT, 5, '0')
    FROM numerados n
    JOIN folio_secuencia f ON f.anio = n.anio
    WHERE n.g = t.g;

    UPDATE folio_secuencia f
    SET ultimo = f.ultimo + c.cuantos
    FROM (SELECT EXTRACT(YEAR FROM creado_en AT TIME ZONE 'UTC')::INT AS anio, count(*) AS cuantos
          FROM carga_ticket GROUP BY 1) c
    WHERE c.anio = f.anio;

    INSERT INTO ticket (folio, titulo, descripcion, categoria, prioridad, estado,
                        solicitante_id, tecnico_id, activo_id, creado_en, asignado_en,
                        primera_respuesta_en, resuelto_en, cerrado_en, fecha_limite_sla,
                        sla_vencido, sla_en_riesgo)
    SELECT t.folio,
           'Ticket de carga ' || t.g || ': falla de ' || lower(t.categoria),
           'Ticket generado para la prueba de carga del Sprint 5 (k6). Categoría ' || t.categoria
               || ', prioridad ' || t.prioridad || '.',
           t.categoria, t.prioridad, t.estado,
           s.id,
           CASE WHEN t.asignado_en IS NOT NULL THEN tec.id END,
           t.activo_id, t.creado_en, t.asignado_en, t.primera_respuesta_en,
           t.resuelto_en, t.cerrado_en, t.fecha_limite_sla, t.sla_vencido, t.sla_en_riesgo
    FROM carga_ticket t
    JOIN usuario s   ON s.email = t.solicitante
    JOIN usuario tec ON tec.email = t.tecnico
    ORDER BY t.creado_en;

    -- -----------------------------------------------------------------------------------
    -- Historial de estados (un renglón por transición) y comentario de primera respuesta.
    -- -----------------------------------------------------------------------------------
    INSERT INTO historial_estado (ticket_id, usuario_id, estado_anterior, estado_nuevo, fecha, motivo)
    SELECT tk.id, x.usuario_id, x.anterior, x.nuevo, x.fecha, x.motivo
    FROM carga_ticket t
    JOIN ticket tk ON tk.folio = t.folio
    CROSS JOIN LATERAL (VALUES
        (tk.solicitante_id, NULL,         'ABIERTO',    t.creado_en,           NULL),
        (tk.tecnico_id,     'ABIERTO',    'ASIGNADO',   t.asignado_en,         NULL),
        (tk.tecnico_id,     'ASIGNADO',   'EN_PROCESO', t.primera_respuesta_en, NULL),
        (tk.tecnico_id,     'EN_PROCESO', 'EN_ESPERA',  t.en_espera_en,        'Se espera respuesta del solicitante'),
        (tk.tecnico_id,     'EN_PROCESO', 'RESUELTO',   t.resuelto_en,         NULL),
        (NULL::BIGINT,      'RESUELTO',   'CERRADO',    t.cerrado_en,          'Cierre automático a los 5 días'),
        (tk.solicitante_id, 'ABIERTO',    'CANCELADO',  t.cancelado_en,        'Cancelado por el solicitante')
    ) AS x (usuario_id, anterior, nuevo, fecha, motivo)
    WHERE x.fecha IS NOT NULL
    ORDER BY tk.id, x.fecha;

    INSERT INTO comentario (ticket_id, autor_id, texto, interno, creado_en)
    SELECT tk.id, tk.tecnico_id, 'Revisando el reporte; en breve te doy seguimiento.', FALSE,
           tk.primera_respuesta_en
    FROM carga_ticket t
    JOIN ticket tk ON tk.folio = t.folio
    WHERE tk.primera_respuesta_en IS NOT NULL;

    RAISE NOTICE 'Datos de carga: % tickets insertados.', v_total;
END;
$$;

-- Estadísticas al día para que los planes de ejecución reflejen los 10 000 tickets.
ANALYZE usuario;
ANALYZE ticket;
ANALYZE historial_estado;
ANALYZE comentario;
