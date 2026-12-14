# Checklist OWASP API Security Top 10 — TI-Desk v0.5.0

- **Versión revisada:** v0.5.0 (rama `main`, commit `a84868e`, 29 de noviembre de 2026)
- **Referencia:** OWASP API Security Top 10, edición 2023
- **Responsable:** Sashid Blanco Garrido (Arquitecta de software / Líder técnico)
- **Estado:** Aprobado con condiciones (ver sección 4)

## 1. Resultado

La v0.5.0 no tiene hallazgos críticos ni altos. Se registraron 4 hallazgos medios y 4 bajos, ninguno bloqueante para el parcial.

| Severidad | Hallazgos |
|-----------|-----------|
| Crítica | 0 |
| Alta | 0 |
| Media | 4 |
| Baja | 4 |

**Alcance:** código de `main`, configuración de Spring, `Dockerfile`, pipeline de CI y Dependabot. Endpoints revisados: autenticación, usuarios, tickets y comentarios. El inventario de activos se revisó en su Pull Request (#33).

**Severidad:** *Crítica* o *Alta*, un usuario accede a datos o acciones ajenas o la cuenta puede ser tomada; bloquea la versión. *Media*, debilidad explotable con esfuerzo o que contradice una regla del anteproyecto; se corrige en la siguiente versión. *Baja*, buena práctica pendiente sin impacto directo.

## 2. Checklist por categoría

Las rutas empiezan en `src/main/java/mx/edu/tidesk/ti_desk/`.

| Categoría | Estado | Evidencia | Hallazgos |
|-----------|--------|-----------|-----------|
| API1 Autorización por objeto (BOLA / IDOR) | Cumple | El usuario sale del token (`seguridad/UsuarioActualJwt`), nunca de la URL. Todo ticket se busca con la regla por rol (`TicketService.buscarVisible`); si no le corresponde, 404. Pruebas: `TicketFlujoIntegracionTest`, `TicketIntegracionTest` | — |
| API2 Autenticación rota | Cumple con observaciones | JWT HS256 verificado, clave mínima de 32 bytes, 30 minutos (`JwtService`). BCrypt. Login con el mismo 401 en los tres casos y hash señuelo (`AuthService`). Usuario desactivado rechazado en cada petición (`JwtAuthenticationFilter`) | H-01, H-02, H-03 |
| API3 Autorización por propiedad (BOPLA) | Cumple | DTO de entrada y salida en todos los endpoints. El registro no acepta rol; crear ticket no acepta estado ni solicitante; ninguna respuesta incluye `passwordHash` | C-1 |
| API4 Consumo de recursos sin límite | Cumple con observaciones | `@Size` en todos los textos de entrada. Tickets paginados con máximo de 100 | H-02, H-06 |
| API5 Autorización por función (BFLA) | Cumple | `@PreAuthorize("hasRole('ADMIN')")` en administración de usuarios. Permisos por acción en tickets (`TicketService.verificarPermiso`). Comentario interno solo TECNICO y ADMIN | C-1 |
| API6 Acceso a flujos sensibles del negocio | Cumple con observaciones | El registro siempre crea rol USUARIO y exige correo `@unistmo.edu.mx` | H-01, H-02 |
| API7 Falsificación de peticiones del servidor (SSRF) | No aplica | La API no hace peticiones a URL enviadas por el cliente | — |
| API8 Configuración de seguridad incorrecta | Cumple con observaciones | Sin sesiones ni cookies (CSRF desactivado con justificación). Errores en ProblemDetail sin trazas. Actuator con `show-details: never`. Contenedor sin privilegios. Sin secretos en el repositorio | H-04, H-05, H-07, H-08 |
| API9 Inventario de la API | Cumple | Versión en la ruta (`/api/v1`). OpenAPI generado por springdoc. Semilla de prueba solo con el perfil `dev` | H-07 |
| API10 Consumo inseguro de otras API | No aplica | No consume servicios externos en esta versión. Revisar en v1.0.0 con el correo (RF-12) | — |

## 3. Hallazgos y acciones

| ID | Severidad | Categoría | Hallazgo | Acción | Responsable | Versión meta |
|----|-----------|-----------|----------|--------|-------------|--------------|
| H-01 | Media | API2, API6 | El registro responde 409 si el correo ya existe: permite saber qué correos están registrados | Responder igual en ambos casos y avisar por correo al dueño de la cuenta | Sashid | v1.0.0 |
| H-02 | Media | API2, API4, API6 | Login y registro no limitan intentos | Límite por IP y por correo, con 429 en ProblemDetail | Sashid | v1.0.0 |
| H-03 | Media | API2, API6 | El registro no verifica que la persona sea dueña del correo | Activar la cuenta con un enlace enviado por correo (RF-12) | Sashid, con Fernando | v1.0.0 |
| H-08 | Media | API8 | El CI no escanea vulnerabilidades de dependencias ni de la imagen (el anteproyecto pide Trivy u OWASP Dependency-Check) | Agregar el escaneo al pipeline, fallando con hallazgos críticos o altos | Yahir | v1.0.0 |
| H-04 | Baja | API8 | `application.yml` usa `postgres` como usuario y contraseña por defecto | Quitar los valores por defecto fuera del perfil `dev` | Ulises | v1.0.0 |
| H-05 | Baja | API8 | `show-sql: true` en la configuración base | Pasarlo al perfil `dev` | Ulises | v1.0.0 |
| H-06 | Baja | API4 | Las listas de usuarios y de comentarios no están paginadas | Paginar con máximo de 100 | Sashid, Ulises | v1.0.0 |
| H-07 | Baja | API8, API9 | Swagger UI es público en todos los entornos | Público solo en desarrollo y pruebas | Sashid | v1.0.0 |

## 4. Condiciones para liberar la v0.5.0

- [x] **C-1.** El inventario de activos (#33) entra con alta solo para ADMIN, consulta para ADMIN y TECNICO, DTO en entrada y salida, y pruebas por rol. Cumplida: integrado el 29 de noviembre de 2026.
- [x] **C-2.** Sin secretos en el repositorio. Se detectó un `JWT_SECRET` con valor en `.env.example` dentro del #33 y se corrigió antes de integrar. Cumplida el 29 de noviembre de 2026.
- [ ] **C-3.** Pipeline en verde en el commit que se etiquete como `v0.5.0`. Pendiente: la etiqueta todavía no existe.

## 5. Firma

Revisé el código de `main` contra el OWASP API Security Top 10 (2023). La v0.5.0 no tiene hallazgos críticos ni altos; los medios y bajos quedan registrados con responsable y versión meta. La firma queda definitiva al cumplirse la condición C-3.

| | |
|---|---|
| Responsable | Sashid Blanco Garrido, Arquitecta de software / Líder técnico |
| Versión revisada | v0.5.0 (commit `a84868e`) |
| Fecha de revisión | 29 de noviembre de 2026 |
| Firma | Sashid Blanco Garrido |

Próxima revisión: antes de la v1.0.0, incluyendo correo (RF-12), dashboard (RF-15) y métricas (RF-16).