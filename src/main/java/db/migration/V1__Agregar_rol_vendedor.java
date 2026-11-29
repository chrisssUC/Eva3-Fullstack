package db.migration;

import java.sql.SQLException;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

public class V1__Agregar_rol_vendedor extends BaseJavaMigration {

    private static final Set<String> ROLES_EXISTENTES = Set.of(
            "'ADMINISTRADOR'", "'CLIENTE'", "'COCINERO'",
            "'JEFE_COCINA'", "'MESERO'", "'REPARTIDOR'");
    private static final String VENDEDOR = "'VENDEDOR'";

    @Override
    public void migrate(Context context) throws SQLException {
        String consulta = """
                SELECT c.COLUMN_TYPE, c.IS_NULLABLE, c.COLUMN_DEFAULT,
                       c.CHARACTER_SET_NAME, c.COLLATION_NAME, c.EXTRA, c.COLUMN_COMMENT
                FROM information_schema.TABLES t
                LEFT JOIN information_schema.COLUMNS c
                  ON c.TABLE_SCHEMA = t.TABLE_SCHEMA AND c.TABLE_NAME = t.TABLE_NAME AND c.COLUMN_NAME = 'rol'
                WHERE t.TABLE_SCHEMA = DATABASE() AND t.TABLE_NAME = 'usuarios'
                """;

        try (var statement = context.getConnection().createStatement();
             var columna = statement.executeQuery(consulta)) {
            if (!columna.next()) {
                return;
            }

            String tipo = columna.getString("COLUMN_TYPE");
            if (tipo == null || !tipo.matches("enum[(]'[A-Z_]+'(?:,'[A-Z_]+')*[)]")) {
                throw new SQLException("usuarios.rol no tiene un ENUM compatible.");
            }

            var roles = Arrays.stream(tipo.substring(5, tipo.length() - 1).split(","))
                    .collect(Collectors.toSet());
            if (!roles.containsAll(ROLES_EXISTENTES)) {
                throw new SQLException("usuarios.rol no contiene todos los roles existentes.");
            }
            if (roles.contains(VENDEDOR)) {
                return;
            }

            String charset = columna.getString("CHARACTER_SET_NAME");
            String collation = columna.getString("COLLATION_NAME");
            if (!"NO".equals(columna.getString("IS_NULLABLE"))
                    || columna.getString("COLUMN_DEFAULT") != null
                    || !"".equals(columna.getString("EXTRA"))
                    || !"".equals(columna.getString("COLUMN_COMMENT"))
                    || charset == null || !charset.matches("[a-zA-Z0-9_]+")
                    || collation == null || !collation.matches("[a-zA-Z0-9_]+")) {
                throw new SQLException("usuarios.rol tiene atributos que requieren revisión antes de migrar.");
            }

            String nuevoTipo = tipo.substring(0, tipo.length() - 1) + "," + VENDEDOR + ")";
            try (var alter = context.getConnection().createStatement()) {
                alter.executeUpdate("ALTER TABLE usuarios MODIFY COLUMN rol " + nuevoTipo
                        + " CHARACTER SET " + charset + " COLLATE " + collation
                        + " NOT NULL, ALGORITHM=INPLACE, LOCK=NONE");
            }
        }
    }
}
