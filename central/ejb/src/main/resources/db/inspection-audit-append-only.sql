-- Auditoría de fiscalización, de solo agregado.
-- Lo aplica AuditoriaAppendOnlyStartup al desplegar. Es idempotente.
-- Hibernate crea la tabla; este script solo agrega el trigger.
--
-- Límite: el trigger frena a la aplicación, también si el usuario de la app es dueño
-- de la tabla. Un superusuario de la base puede saltearlo
-- (por ejemplo con session_replication_role = replica).

CREATE OR REPLACE FUNCTION fn_inspection_audit_append_only()
RETURNS trigger
LANGUAGE plpgsql
AS $$
BEGIN
    RAISE EXCEPTION 'inspection_audit es de solo agregado';
END;
$$;

---

DROP TRIGGER IF EXISTS trg_inspection_audit_append_only ON inspection_audit;

---

CREATE TRIGGER trg_inspection_audit_append_only
    BEFORE UPDATE OR DELETE ON inspection_audit
    FOR EACH ROW
    EXECUTE FUNCTION fn_inspection_audit_append_only();
