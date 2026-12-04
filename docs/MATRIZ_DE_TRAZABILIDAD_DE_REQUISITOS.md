# MATRIZ DE TRAZABILIDAD DE REQUISITOS - TI-DESK

**Versión:** 1.3  
**Sprint:** 3  
**Responsable:** Melisa Vasquez (Product Owner / Analista de requisitos)  
**Fecha:** Noviembre 2026

## 1. Módulo: Inventario de Activos de TI (Melisa - Sprint 2/3)

- **ID Requisito:** RF-13 (Administrar inventario de activos)
  - **Prioridad:** M (Must have)
  - **Dueño:** Melisa
  - **Implementación (Código):** `ActivoController.java`, `ActivoService.java`, `ActivoRepository.java`, `V4__agregar_tipo_servidor.sql` (Alta y consulta implementadas con DTO y seguridad).
  - **Pruebas Automatizadas:** `ActivoServiceTest.java`, `ActivoControllerTest.java`.
  - **Validación Manual (UAT):** Evidencia en Postman: Creación de un activo con respuesta 201 Created.
  - **Estado:** Completado (Nota: La edición, baja lógica y búsqueda quedan pendientes para el Sprint 4 según O-07).
- **ID Requisito:** RF-14 (Consultar el historial de tickets de un activo)
  - **Prioridad:** S (Should have)
  - **Dueño:** Melisa
  - **Implementación (Código):** Pendiente para el siguiente PR (no implementado aún).
  - **Estado:** Pendiente

## 2. Módulo: Tickets (Ulises - Incluido por dependencia)

- **ID Requisito:** RF-04 (Crear ticket)
  - **Prioridad:** M
  - **Dueño:** Ulises
  - **Implementación (Código):** `TicketController.java`, `TicketService.java`.
  - **Estado:** Completado

## 3. Módulo: Seguridad y Autenticación (Sashi - Incluido por dependencia)

- **ID Requisito:** RF-01 / RF-02 (Registro e inicio de sesión con JWT)
  - **Prioridad:** M
  - **Dueño:** Sashi
  - **Implementación (Código):** `AuthController.java`, `JwtService.java`, `SecurityConfig.java`.
  - **Estado:** Completado

## 4. Módulo: Motor de SLA y Notificaciones (Fernando - Sprint 3)

- **ID Requisito:** RF-10 (Calcular fecha límite de SLA)
  - **Prioridad:** M
  - **Dueño:** Fernando
  - **Implementación (Código):** `CalculadoraSla.java` (Uso de `@Scheduled` y `Clock`).
  - **Pruebas Automatizadas:** `CalculadoraSlaTest.java`.
  - **Validación Manual (UAT):** Validado en Postman (Ticket CRÍTICO calcula +4h).
  - **Estado:** Completado
- **ID Requisito:** RF-11 (Revisar tickets vencidos o en riesgo)
  - **Prioridad:** M
  - **Dueño:** Fernando
  - **Implementación (Código):** `RevisorSlaJob.java` (con `@Scheduled` cada 5 min).
  - **Pruebas Automatizadas:** `RevisorSlaJobTest.java`.
  - **Validación Manual (UAT):** Validado (el Job marca tickets vencidos en BD).
  - **Estado:** Completado
- **ID Requisito:** RF-12 (Enviar correos de notificación)
  - **Prioridad:** S
  - **Dueño:** Fernando
  - **Implementación (Código):** `NotificacionListener.java`, `JavaMailSender`.
  - **Estado:** En Progreso (Aún no se ha integrado el PR de Fernando).

## 5. Resumen de Cobertura

- **Sprint 2:** 2/2 requisitos (RF-13, RF-14) - RF-14 pendiente por alcance.
- **Sprint 3:** RF-10 y RF-11 completados. RF-12 en progreso.
- **Integración:** Validada la comunicación entre módulos.
