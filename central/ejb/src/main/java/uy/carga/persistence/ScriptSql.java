package uy.carga.persistence;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Parte un script en sentencias separadas por una línea que contiene solo {@code ---}.
 * Así el cuerpo {@code $$ ... $$} de una función, que tiene punto y coma, queda en una sola sentencia.
 */
public final class ScriptSql {

    static final String RESOURCE_AUDIT = "db/inspection-audit-append-only.sql";
    static final String RESOURCE_SEED = "db/seed-inspection-dev.sql";

    private static final Pattern SEPARATOR = Pattern.compile("(?m)^---\\s*$");

    private ScriptSql() {
    }

    public static List<String> statements(String script) {
        List<String> statements = new ArrayList<>();
        for (String parte : SEPARATOR.split(script)) {
            String statement = parte.trim();
            if (!statement.isEmpty()) {
                statements.add(statement);
            }
        }
        return statements;
    }

    static String read(String resource) {
        InputStream in = ScriptSql.class.getClassLoader().getResourceAsStream(resource);
        if (in == null) {
            throw new IllegalStateException("No está el script " + resource);
        }
        try (InputStream recursoAbierto = in) {
            return new String(recursoAbierto.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
