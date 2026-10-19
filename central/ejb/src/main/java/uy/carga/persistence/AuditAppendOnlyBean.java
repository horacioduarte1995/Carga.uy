package uy.carga.persistence;

import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.sql.Statement;
import java.util.List;
import org.hibernate.Session;

/**
 * Instala el trigger en una transacción del contenedor. Si esta alta falla, no queda aplicada a medias.
 */
@Stateless
public class AuditAppendOnlyBean {

    @PersistenceContext(unitName = "centralPersistenceUnit")
    private EntityManager em;

    @TransactionAttribute(TransactionAttributeType.REQUIRED)
    public void install() {
        List<String> statements = ScriptSql.statements(ScriptSql.read(ScriptSql.RESOURCE_AUDIT));
        Session session = em.unwrap(Session.class);
        session.doWork(connection -> {
            try (Statement statement = connection.createStatement()) {
                for (String sql : statements) {
                    statement.execute(sql);
                }
            }
        });
    }
}
