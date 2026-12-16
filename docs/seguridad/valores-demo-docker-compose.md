# Valores de demostración en docker-compose.yml

- **Responsable:** Sashid (seguridad)
- **Fecha:** 15 de diciembre de 2026
- **Relacionado:** issue #144 (cierre del Sprint 4), checklist OWASP v0.5.0 (C-2), tarea S5-18

## Resultado de la revisión

Los valores que aparecen en `docker-compose.yml` son **solo para demostración y desarrollo local**. No son secretos reales y ningún entorno real los usa.

| Variable | Valor por defecto en el compose | Para qué sirve |
|----------|---------------------------------|----------------|
| `POSTGRES_PASSWORD` | `tidesk_secret` | Contraseña de la base local en Docker |
| `JWT_SECRET` | `dev-tidesk-jwt-secret-key-2026-change-in-prod-...` | Firma de los tokens en desarrollo |
| `ADMIN_EMAIL` / `ADMIN_PASSWORD` | `admin@tidesk.local` / `Admin123!` | Administrador inicial para la demo |

## Por qué es seguro

1. Cada valor está escrito como `${VARIABLE:-valor_demo}`: si la variable existe en el archivo `.env` o en el entorno, el compose usa esa y **descarta el valor de demo**.
2. El archivo `.env` está en `.gitignore` y nunca se sube al repositorio.
3. En el pipeline y en cualquier despliegue, los valores reales viven en **GitHub Secrets**.

## Regla para cualquier despliegue fuera de una laptop

Antes de levantar TI-Desk en un servidor (entorno de pruebas o producción), se deben definir en `.env` o en GitHub Secrets, con valores propios:

- `JWT_SECRET`: mínimo 32 caracteres aleatorios (por ejemplo, `openssl rand -base64 48`).
- `ADMIN_PASSWORD`: contraseña robusta, distinta de la de demo.
- `POSTGRES_PASSWORD`: contraseña propia de la base.

Si alguno de estos valores de demo aparece en un entorno desplegado, se considera un hallazgo **alto** del checklist OWASP (API8, configuración de seguridad incorrecta).