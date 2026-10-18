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

    static final String RECURSO_AUDITORIA = "db/auditoria-fiscalizacion-append-only.sql";
    static final String RECURSO_SEED = "db/seed-fiscalizacion-dev.sql";

    private static final Pattern SEPARADOR = Pattern.compile("(?m)^---\\s*$");

    private ScriptSql() {
    }

    public static List<String> sentencias(String script) {
        List<String> sentencias = new ArrayList<>();
        for (String parte : SEPARADOR.split(script)) {
            String sentencia = parte.trim();
            if (!sentencia.isEmpty()) {
                sentencias.add(sentencia);
            }
        }
        return sentencias;
    }

    static String leer(String recurso) {
        InputStream in = ScriptSql.class.getClassLoader().getResourceAsStream(recurso);
        if (in == null) {
            throw new IllegalStateException("No está el script " + recurso);
        }
        try (InputStream recursoAbierto = in) {
            return new String(recursoAbierto.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
