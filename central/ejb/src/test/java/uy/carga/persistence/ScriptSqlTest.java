package uy.carga.persistence;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScriptSqlTest {

    @Test
    void elScriptDeAuditoriaQuedaEnTresSentenciasIdempotentes() {
        List<String> statements = ScriptSql.statements(ScriptSql.read(ScriptSql.RESOURCE_AUDIT));

        assertEquals(3, statements.size());
        assertTrue(statements.get(0).contains("CREATE OR REPLACE FUNCTION fn_inspection_audit_append_only"));
        assertTrue(statements.get(0).contains("RAISE EXCEPTION"));
        assertTrue(statements.get(1).startsWith("DROP TRIGGER IF EXISTS trg_inspection_audit_append_only"));
        assertTrue(statements.get(2).contains("CREATE TRIGGER trg_inspection_audit_append_only"));
        assertTrue(statements.get(2).contains("BEFORE UPDATE OR DELETE ON inspection_audit"));
        assertFalse(String.join("\n", statements).contains("REVOKE"));
    }

    @Test
    void elCuerpoDeLaFuncionNoSePartePorElPuntoYComa() {
        String script = """
                CREATE OR REPLACE FUNCTION f()
                AS $$
                BEGIN
                    RAISE EXCEPTION 'no';
                END;
                $$;
                ---
                DROP TRIGGER IF EXISTS t ON inspection_audit;
                """;

        List<String> statements = ScriptSql.statements(script);

        assertEquals(2, statements.size());
        assertTrue(statements.get(0).contains("RAISE EXCEPTION"));
        assertTrue(statements.get(1).startsWith("DROP TRIGGER IF EXISTS"));
    }

    @Test
    void elSeedDeDesarrolloEsIdempotenteYCubreEstadosYRoles() {
        List<String> statements = ScriptSql.statements(ScriptSql.read(ScriptSql.RESOURCE_SEED));
        String script = String.join("\n", statements);

        assertEquals(34, statements.size());
        assertTrue(script.contains("ON CONFLICT (id) DO NOTHING"));
        assertTrue(script.contains("WHERE NOT EXISTS"));
        assertTrue(script.contains("214567890012"));
        assertTrue(script.contains("219876540013"));
        assertTrue(script.contains("dev-funcionario"));
        assertTrue(script.contains("dev-ciudadano-a"));
        assertTrue(script.contains("dev-ciudadano-b"));
        assertTrue(script.contains("dev-chofer"));
        assertTrue(script.contains("'DETECTADA'"));
        assertTrue(script.contains("'NOTIFICADA'"));
        assertTrue(script.contains("'EN_DESCARGO'"));
        assertTrue(script.contains("'CONFIRMADA'"));
        assertTrue(script.contains("'DESESTIMADA'"));
        assertTrue(script.contains("EXCESO_CARGA"));
        assertTrue(script.contains("VEHICULO_SIN_HABILITACION"));
        assertTrue(script.contains("VIAJE_SIN_GUIA"));
        assertTrue(script.contains("DESVIO_DE_RUTA"));
        assertTrue(script.contains("VALUES (1, 10)"));
        assertTrue(script.contains("AT TIME ZONE 'America/Montevideo'"));
        assertFalse(script.contains("CURRENT_DATE"));
        assertFalse(script.contains("REVOKE"));
    }
}
