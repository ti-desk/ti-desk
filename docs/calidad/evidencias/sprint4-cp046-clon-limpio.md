# CP-046 · docker compose up en máquina limpia (Sprint 4)

- **Responsable:** Brenda Nashelly Gómez Reyes, QA
- **Fecha:** 07/12/2026 (la hora de las respuestas está en las capturas, GMT)
- **Commit probado:** `9966220` (`main`, PR #126), clon nuevo en `C:\Users\brena\AppData\Local\Temp\ti-desk-limpio`
- **Entorno:** Windows, Docker Desktop. Sin archivo `.env`, sin editar nada tras clonar.
- **Comandos:** `git clone https://github.com/ti-desk/ti-desk.git ti-desk-limpio`, `docker compose up -d --build`, `docker compose ps`

## Resultado

| Comprobación | Resultado | Evidencia |
| :--- | :--- | :--- |
| El clon queda en el commit esperado | Pasó | `sprint4-cp046-05-git-log-9966220.png` |
| `db` y `mail` healthy, `api` Up | Pasó | `sprint4-cp046-06-compose-ps.png` |
| Swagger abre en `localhost:8080/swagger-ui.html` | Pasó | Capturas con la contraseña de la demo; QA las conserva y no se suben al repositorio |
| Login con `admin.demo@unistmo.edu.mx` responde 200 con token Bearer | Pasó | Capturas con la contraseña de la demo; QA las conserva y no se suben al repositorio |
| Login con `usuario.demo@unistmo.edu.mx` responde 200 | Pasó | Capturas con la contraseña de la demo; QA las conserva y no se suben al repositorio |
| Login con `tecnico.demo@unistmo.edu.mx` responde 200 | Pasó | Capturas con la contraseña de la demo; QA las conserva y no se suben al repositorio |
| Mailpit abre en `localhost:8025` | Pasó | `sprint4-cp046-10-mailpit-correo-cierre.png` (muestra el correo "[TI-Desk] TID-2026-00014: ahora está Cerrado") |
| Datos demo: `GET /api/v1/tickets` devuelve `totalElementos` 19 y `GET /api/v1/activos` devuelve 10 activos (sesión admin) | Pasó | `sprint4-cp046-07-tickets-19-y-cerrado-rf09.png` (tickets); la de activos se conserva con QA por mostrar un token |
| Ticket resuelto hace más de 5 días cerrado por el cierre automático (RF-09): `TID-2026-00014` aparece en estado `CERRADO` | Pasó | `sprint4-cp046-07-tickets-19-y-cerrado-rf09.png` y `sprint4-cp046-09-log-cierre-automatico.png` (log de `CierreAutomaticoJob`: "Cierre automático: 1 ticket(s) cerrado(s)", 07:45:35Z) |

## Ejecución de pruebas automáticas sobre el mismo commit

`.\mvnw.cmd -B clean verify` en la carpeta de trabajo, `main` en `9966220`:

- 560 pruebas, 0 fallos, 0 errores, 1 omitida (`@Disabled` en `InventarioIntegracionTest`, D-07)
- SpotBugs: 0 errores. JaCoCo: todas las verificaciones cumplidas (mínimo 60 % de líneas).
- Cobertura según `jacoco.csv`: líneas 96.2 % (1080 de 1123), instrucciones 96.6 %, ramas 88.0 %, métodos 95.5 %.
- BUILD SUCCESS en 2 min 12 s.
