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
 * Corre el seed de desarrollo en una transacción. Si una sentencia falla, no queda a medias.
 */
@Stateless
public class SeedFiscalizacionBean {

    @PersistenceContext(unitName = "centralPersistenceUnit")
    private EntityManager em;

    @TransactionAttribute(TransactionAttributeType.REQUIRED)
    public void cargar() {
        List<String> sentencias = ScriptSql.sentencias(ScriptSql.leer(ScriptSql.RECURSO_SEED));
        Session session = em.unwrap(Session.class);
        session.doWork(connection -> {
            try (Statement statement = connection.createStatement()) {
                for (String sentencia : sentencias) {
                    statement.execute(sentencia);
                }
            }
        });
    }
}
