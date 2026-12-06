# 🛠️ TI-Desk — Sistema de Mesa de Ayuda ITIL 4

[![Build & Test CI](https://github.com/ti-desk/ti-desk/actions/workflows/ci.yml/badge.svg)](https://github.com/ti-desk/ti-desk/actions/workflows/ci.yml)
[![JaCoCo Quality Gate](https://img.shields.io/badge/JaCoCo%20Coverage-%E2%89%A5%2060%25-brightgreen)](https://github.com/ti-desk/ti-desk)
[![Java Version](https://img.shields.io/badge/Java-21%20LTS-blue)](https://www.oracle.com/java/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.1.2-green)](https://spring.io/projects/spring-boot)
[![Database](https://img.shields.io/badge/PostgreSQL-16-blue)](https://www.postgresql.org/)
[![License](https://img.shields.io/badge/License-Academic-orange)]()

**TI-Desk** es una solución web empresarial de gestión de servicios e incidentes de Tecnologías de la Información (ITIL 4) diseñada para el entorno universitario. El sistema automatiza el ciclo de vida completo de la atención a solicitudes, gestión de inventario de activos, acuerdos de nivel de servicio (SLA) y análisis de métricas operativas.

---

## 👥 Equipo de Ingeniería y Roles

| Integrante | Rol Principal | Responsabilidad Clave |
| :--- | :--- | :--- |
| **Profesor** | Product Owner / Evaluador | Definición de visión, evaluación y priorización de entregables |
| **Yahir Antonio Bautista Ramirez** | DevOps / SRE Lead | Infraestructura, CI/CD, Docker, JaCoCo Quality Gates y Métricas |
| **Fernando** | Project Manager / Scrum Master | Gestión del proyecto, Sprints y eliminación de impedimentos |
| **Melisa** | Product Owner / Analista | Definición de historias de usuario, SRS y criterios de aceptación |
| **Sashi** | Lead Architect / Security Lead | Arquitectura de software, autenticación y seguridad JWT |
| **Ulises** | Backend / DBA Lead | Modelado de datos, JPA Hibernate y migraciones Flyway |
| **Brenda** | QA / Test Lead | Estrategia de pruebas, control de calidad y verificación |

---

## 🚀 Stack Tecnológico

- **Lenguaje & Framework:** Java 21 LTS, Spring Boot 4.1.2 (Spring Web, Spring Security, Spring Data JPA).
- **Base de Datos:** PostgreSQL 16 con migraciones automatizadas vía **Flyway** (incluye inicialización de base analítica `tidesk_dw`).
- **Contenerización & Entorno Local:** Docker & Docker Compose (API Spring Boot, PostgreSQL 16, Mailpit SMTP).
- **Integración Continua (CI):** GitHub Actions (`ci.yml` ejecutado en runners de Ubuntu + escaneo de vulnerabilidades con **Trivy**).
- **Calidad de Código & Testing:** JUnit 5, Mockito, Testcontainers, Checkstyle, SpotBugs y **JaCoCo 0.8.16** (Quality Gate obligatorio al 60% de cobertura).
- **Herramientas de Soporte:** Mailpit (servidor SMTP simulado para pruebas de correo).

---

## ⚡ Guía de Inicio Rápido (Quickstart)

### Requisitos Previos
Asegúrate de tener instalados los siguientes componentes en tu máquina local:
- **JDK 21** o superior (Eclipse Temurin recomendado, solo si ejecutarás fuera de Docker).
- **Maven Wrapper (`./mvnw`)** incluido en el repositorio (no requiere instalar Maven globalmente).
- **Docker** & **Docker Compose** activo.
- **Git**.

### 1. Clonar el Repositorio
```bash
git clone [https://github.com/ti-desk/ti-desk.git](https://github.com/ti-desk/ti-desk.git)
cd ti-desk
```

### 2. Configurar Variables de Entorno
Copia la plantilla `.env.example` a `.env` antes de levantar los contenedores y define/verifica las variables obligatorias (`JWT_SECRET`, `ADMIN_EMAIL`, `ADMIN_PASSWORD`):
```bash
cp .env.example .env
```

### 3. Levantar la Infraestructura con Docker Compose
Inicia la base de datos PostgreSQL 16 (`tidesk` y `tidesk_dw`), el servidor SMTP Mailpit y la API en contenedores:
```bash
docker compose up -d --build
```

Verifica que los contenedores estén activos y saludables:
```bash
docker compose ps
```

### 4. Ejecución Local en Modo Desarrollo (Opcional)
Si deseas levantar únicamente PostgreSQL (`db`) y Mailpit (`mail`) en Docker y correr Spring Boot desde tu consola:
```bash
docker compose up -d db mail
./mvnw spring-boot:run
```
*(Utiliza las credenciales definidas en `.env` y `docker-compose.yml`: Usuario `tidesk`, Contraseña `tidesk_secret`, Puerto `5432`).*

### 5. Puntos de Acceso del Entorno Local
- **API Base:** `http://localhost:8080`
- **Documentación Interactiva (Swagger UI):** `http://localhost:8080/swagger-ui.html`
- **Bandeja de Correos Simulados (Mailpit):** `http://localhost:8025`
- **PostgreSQL (`db`):** `localhost:5432` (Bases: `tidesk` / `tidesk_dw`, Usuario: `tidesk`, Contraseña: `tidesk_secret`)

### 6. Ejecutar Pruebas y Quality Gates en Local
Para ejecutar las pruebas unitarias, integración con Testcontainers, Checkstyle, SpotBugs y generar el reporte de cobertura JaCoCo:
```bash
./mvnw -B verify
```