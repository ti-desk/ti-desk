# Manual de Usuario - Sistema TI-Desk

## 1. Registro de Usuario

Para crear una cuenta, abra Postman y realice una petición POST a la ruta /api/v1/auth/registro. En el cuerpo (Body) en formato JSON, ingrese su nombre completo, correo institucional y una contraseña segura. Al enviar la petición, el servidor responderá con un código 201 Created indicando que el usuario se registró exitosamente con el rol de USUARIO por defecto.

> (Insertar captura del Registro exitoso con 201 Created)

## 2. Inicio de Sesión

Para acceder al sistema, realice una petición POST a la ruta /api/v1/auth/login enviando su correo y contraseña. Si las credenciales son correctas, el servidor responderá con un código 200 OK y un token de seguridad (JWT). Copie este token, ya que será necesario para las siguientes peticiones.

> (Insertar captura del Login exitoso con 200 OK)

## 3. Crear un Activo en el Inventario

Una vez autenticado, vaya a la pestaña "Authorization" y configure el tipo "Bearer Token" pegando el token obtenido. Luego, realice una petición POST a /api/v1/activos enviando los datos del equipo (etiqueta de inventario, tipo, marca, etc.). El servidor responderá con un código 201 Created y los datos del activo registrado.

> (Insertar captura de la creación del Activo)

## 4. Crear un Ticket de Soporte

Para solicitar ayuda técnica, realice una petición POST a /api/v1/tickets. Incluya un título, descripción del problema, categoría, prioridad (ej. ALTA) y el ID del activo afectado. El sistema calculará automáticamente la fecha límite de resolución (SLA) y responderá con el ticket creado.

> (Insertar captura de la creación del Ticket)

## 5. Consultar el Historial de un Activo (Próximamente)

En futuras versiones, podrá consultar los tickets asociados a un activo mediante una petición GET a /api/v1/activos/{id}/tickets.

## Capturas de pantalla

![Captura 1](media/image1.png)

![Captura 2](media/image2.png)

![Captura 3](media/image3.png)

![Captura 4](media/image4.png)

![Captura 5](media/image5.png)

![Captura 6](media/image6.png)

![Captura 7](media/image7.png)
