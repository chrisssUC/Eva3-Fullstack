# Sabor Casero Backend

## Migración del rol VENDEDOR en MySQL

Antes de actualizar una instalación existente, respalda su base y comprueba que la conexión de Spring Boot apunta al esquema correcto. El usuario de conexión necesita permisos para crear y actualizar el historial de Flyway y para ejecutar `ALTER TABLE` sobre `usuarios` cuando falte el nuevo rol.

Arranca el backend con la configuración habitual de MySQL. Flyway registra como versión base `0` un esquema existente sin historial y ejecuta la migración `1`. Esta conserva los valores y atributos de `usuarios.rol` y agrega `VENDEDOR` al final. Si el valor ya existe, se registra la migración sin alterar la columna. Para verificarla, consulta la versión `1` en `flyway_schema_history` y revisa que el tipo de `usuarios.rol` incluya `VENDEDOR`.

Para una instalación nueva, crea un esquema MySQL vacío y conserva `spring.jpa.hibernate.ddl-auto=update` en el primer arranque. Flyway registra la migración y Hibernate crea las tablas con el rol incluido. El registro público sigue creando cuentas `CLIENTE`. La migración no asigna roles a usuarios.

## Renovación de sesión

El arranque aplica Flyway V2 y añade la tabla `sesiones`. Los JWT de acceso emitidos antes de esta versión carecen de identificador de sesión y requieren iniciar sesión una vez.

El frontend debe enviar `POST /api/v1/sesion/login` al Gateway; este lo redirige internamente a `/api/v1/auth/login`. La respuesta entrega el JWT de acceso en JSON y la renovación en una cookie HttpOnly con SameSite=Strict y ruta `/api/v1/sesion`. Usa HTTPS fuera de loopback y sirve React y el Gateway bajo el mismo origen. Las rutas públicas `POST /api/v1/sesion/renovar` y `POST /api/v1/sesion/logout` requieren esa cookie y la cabecera `X-Sabor-Sesion: 1` que envía React. La renovación tiene una vigencia absoluta de siete días. Cada uso emite una cookie nueva y reutilizar una anterior revoca toda la sesión. Cerrar sesión revoca también el acceso asociado.

Para verificarlo, inicia sesión, recarga la página y observa en Red que `/api/v1/sesion/renovar` responde 200 sin reenviar credenciales. Cierra la sesión y comprueba que otra recarga solicite autenticación. Evita compartir capturas de las cabeceras o los cuerpos de autenticación.

## Administración de usuarios

Las rutas `/api/v1/usuarios` permiten listar y consultar usuarios (`GET`), crear (`POST`), actualizar (`PUT`) y desactivar (`DELETE`) cuentas. Todas requieren el rol `ADMINISTRADOR`; las respuestas no incluyen contraseñas y las contraseñas nuevas se almacenan cifradas.

`DELETE` desactiva la cuenta en vez de eliminar la fila, para conservar los pedidos asociados. Un administrador no puede desactivar su propia cuenta ni retirar el último administrador activo. Para reactivar una cuenta se utiliza `PUT` con `activo: true`; en las actualizaciones, una contraseña vacía conserva la existente.

## Gateway local y rutas públicas

El Gateway está en `gateway/`, dentro de este repositorio backend. Desde la raíz de `Eva3-Fullstack`, ejecuta el backend (`.\mvnw.cmd spring-boot:run`, puerto 8080) y, en otra terminal, el Gateway (`.\mvnw.cmd -f gateway\pom.xml spring-boot:run`, puerto 8081). En `SaborCasero-Frontend`, inicia `npm run dev`; Vite envía `/api` al Gateway.

El Gateway expone alias públicos que ocultan las rutas internas:

| Alias consumido por el frontend | Ruta interna del backend |
| --- | --- |
| `/api/v1/catalogo` | `/api/v1/productos` |
| `/api/v1/ventas` | `/api/v1/pedidos` |
| `/api/v1/cuentas` | `/api/v1/usuarios` |
| `/api/v1/sesion` | `/api/v1/auth` |

Configura `BACKEND_URI` si el backend no está en `http://localhost:8080`, o `GATEWAY_PORT` para cambiar el puerto público. La cookie HttpOnly de renovación usa el alias `/api/v1/sesion`, por lo que las operaciones de login, renovación y cierre deben pasar por el Gateway.

## Reporte de ventas y devoluciones

El panel de administración consulta `GET /api/v1/ventas/reportes?desde=AAAA-MM-DD&hasta=AAAA-MM-DD`. El reporte considera ventas los pedidos `ENTREGADO`; separa ventas brutas, devoluciones registradas en el período y neto. Solo un administrador puede consultarlo.

Para registrar una devolución se usa `POST /api/v1/ventas/{pedidoId}/devoluciones` con `{ "detallePedidoId": 7, "cantidad": 1, "motivo": "Producto sin abrir" }`. Solo se aceptan productos de pedidos entregados y unidades aún no devueltas. La operación registra quién la procesó, repone stock y conserva el precio del pedido; no ejecuta una transferencia de dinero externa. `GET /api/v1/ventas/{pedidoId}/devoluciones` devuelve el historial. Flyway V3 crea la tabla `devoluciones` al iniciar el backend.
