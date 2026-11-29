**MATRIZ DE TRAZABILIDAD DE REQUISITOS - TI-DESK  
Versión: 1.2  
Sprint: 3  
Responsable: Melisa Vasquez (Product Owner / Analista de requisitos)  
Fecha: Noviembre 2026

1. Módulo: Inventario de Activos de TI (Melisa - Sprint 2)**

- **ID Requisito: RF-13**

- **Descripción: Administrar inventario de activos (alta, edición, baja lógica, búsqueda por etiqueta o serie).**

- **Prioridad: M (Must have)**

- **Dueño: Melisa**

- **Implementación (Código): ActivoController.java, ActivoService.java, ActivoRepository.java, V4\_\_agregar_tipo_servidor.sql**

- **Pruebas Automatizadas: ActivoServiceTest.java (Pruebas unitarias de lógica de negocio), ActivoControllerTest.java (Pruebas de integración de endpoints POST y GET con @WithMockUser).**

- **Validación Manual (UAT): Evidencia en Postman: Creación exitosa de un activo con respuesta 201 Created.**

- **Estado: Completado**

- **ID Requisito: RF-14**

- **Descripción: Consultar el historial de tickets de un activo.**

- **Prioridad: S (Should have)**

- **Dueño: Melisa**

- **Implementación (Código): ActivoController.java (Endpoint de consulta de tickets), Relación @ManyToOne en entidad Activo.**

- **Pruebas Automatizadas: ActivoControllerTest.java (Verificación de respuesta del endpoint).**

- **Validación Manual (UAT): Evidencia en Postman: Consulta exitosa del historial mostrando el ticket vinculado al activo.**

- **Estado: Completado

2. Módulo: Tickets (Ulises - Incluido por dependencia)  
*(Nota: Este módulo es responsabilidad de Ulises, pero se incluye aquí porque el RF-14 de Melisa depende de su correcto funcionamiento).***

- **ID Requisito: RF-04**

- **Descripción: Crear ticket con título, descripción, categoría, prioridad y activo opcional.**

- **Prioridad: M (Must have)**

- **Dueño: Ulises**

- **Implementación (Código): TicketController.java, TicketService.java, V4\_\_datos_semilla_usuarios.sql**

- **Pruebas Automatizadas: TicketControllerTest.java, TicketServiceTest.java.**

- **Validación Manual (UAT): Evidencia en Postman: Creación de ticket con activoId vinculado, respondiendo 201 Created.**

- **Estado: Completado

3. Módulo: Seguridad y Autenticación (Sashi - Incluido por dependencia)  
*(Nota: Necesario para poder acceder a los endpoints protegidos durante la UAT).***

- **ID Requisito: RF-01 / RF-02**

- **Descripción: Registro e inicio de sesión con token JWT para proteger las rutas.**

- **Prioridad: M (Must have)**

- **Dueño: Sashi**

- **Implementación (Código): AuthController.java, JwtService.java, SecurityConfig.java**

- **Pruebas Automatizadas: JwtServiceTest.java, SecurityConfigTest.java.**

- **Validación Manual (UAT): Evidencia en Postman: Login exitoso obteniendo el token Bearer.**

- **Estado: Completado

4. Módulo: Motor de SLA y Notificaciones (Fernando - Sprint 3)**

- **ID Requisito: RF-10**

- **Descripción: Calcular fecha límite de SLA al crear el ticket y recalcular si cambia la prioridad.**

- **Prioridad: M (Must have)**

- **Dueño: Fernando**

- **Implementación (Código): CalculadoraSla.java (o similar), PoliticaSla.java, Uso de @Scheduled.**

- **Pruebas Automatizadas: CalculadoraSlaTest.java (Pruebas con tiempo fijo usando Clock).**

- **Validación Manual (UAT): Pendiente (Se validará en Postman creando un ticket CRÍTICO y verificando que la fecha límite sea +4h).**

- **Estado: En Progreso**

- **ID Requisito: RF-11**

- **Descripción: Revisar periódicamente tickets vencidos o por vencer (80% del tiempo) y marcarlos.**

- **Prioridad: M (Must have)**

- **Dueño: Fernando**

- **Implementación (Código): RevisorSlaJob.java (con @Scheduled), actualización del campo estado/slaEnRiesgo.**

- **Pruebas Automatizadas: RevisorSlaJobTest.java.**

- **Validación Manual (UAT): Pendiente (Se validará modificando la fecha límite en base de datos y esperando a que el job lo marque como VENCIDO).**

- **Estado: En Progreso**

- **ID Requisito: RF-12**

- **Descripción: Enviar correo al solicitante en cada cambio de estado y al técnico al asignarle o vencer su ticket.**

- **Prioridad: S (Should have)**

- **Dueño: Fernando**

- **Implementación (Código): NotificacionListener.java, JavaMailSender, Plantillas de correo (Mailpit).**

- **Pruebas Automatizadas: NotificacionListenerTest.java (Mockeando JavaMailSender).**

- **Validación Manual (UAT): Pendiente (Se validará revisando la bandeja de entrada de Mailpit en [http://localhost:8025](http://localhost:8025/)).**

- **Estado: En Progreso

Módulo: Inventario de Activos (Melisa)**

- **ID Requisito: RF-13**

  - **Estado: Completado (Alta y consulta implementados con DTO y seguridad por roles).**

- **ID Requisito: RF-14 (Consultar el historial de tickets de un activo).**

  - **Estado: Pendiente para siguiente PR. *(Justificación: Sashi indicó que los endpoints de edición, baja lógica y el historial se implementarán en el Sprint 4).*

Módulo: Motor de SLA y Notificaciones (Fernando)**

- **ID Requisito: RF-10 (Cálculo de SLA)**

  - **Estado: Completado (Validado en Postman con ticket CRÍTICO calculando +4h).**

  - **Implementación: CalculadoraSla.java.**

- **ID Requisito: RF-11 (Revisión de vencidos)**

  - **Estado: Completado (Job programado corriendo cada 5 min).**

  - **Implementación: RevisorSlaJob.java.**

- **ID Requisito: RF-12 (Notificaciones por correo)**

  - **Estado: Completado (Validado en Mailpit).**

  - **Implementación: NotificacionListener.java.**
