# Sabor Casero Backend

## Migración del rol VENDEDOR en MySQL

Antes de actualizar una instalación existente, respalda su base y comprueba que la conexión de Spring Boot apunta al esquema correcto. El usuario de conexión necesita permisos para crear y actualizar el historial de Flyway y para ejecutar `ALTER TABLE` sobre `usuarios` cuando falte el nuevo rol.

Arranca el backend con la configuración habitual de MySQL. Flyway registra como versión base `0` un esquema existente sin historial y ejecuta la migración `1`. Esta conserva los valores y atributos de `usuarios.rol` y agrega `VENDEDOR` al final. Si el valor ya existe, se registra la migración sin alterar la columna. Para verificarla, consulta la versión `1` en `flyway_schema_history` y revisa que el tipo de `usuarios.rol` incluya `VENDEDOR`.

Para una instalación nueva, crea un esquema MySQL vacío y conserva `spring.jpa.hibernate.ddl-auto=update` en el primer arranque. Flyway registra la migración y Hibernate crea las tablas con el rol incluido. El registro público sigue creando cuentas `CLIENTE`. La migración no asigna roles a usuarios.
