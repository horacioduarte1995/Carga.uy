package uy.carga.persistence;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.logging.Logger;
import uy.carga.domain.PeripheralNode;
import uy.carga.domain.PeripheralNodeKind;

/**
 * Si no hay nodos, carga balanzas y tracking con lo que ya está en el entorno.
 * Un alta posterior del administrador no se pisa al reiniciar.
 */
@Stateless
public class PeripheralNodeSeedBean {

    private static final Logger LOG = Logger.getLogger(PeripheralNodeSeedBean.class.getName());

    @PersistenceContext(unitName = "centralPersistenceUnit")
    private EntityManager em;

    public void load() {
        Long count = em.createQuery("SELECT COUNT(n) FROM PeripheralNode n", Long.class).getSingleResult();
        if (count != null && count > 0) {
            return;
        }
        em.persist(node(PeripheralNodeKind.BALANZA, "Balanzas",
                getenv("WEIGHING_NODE_URL", "http://weighing-node:8080"), getenv("WEIGHING_NODE_API_KEY", null)));
        em.persist(node(PeripheralNodeKind.TRACKING, "Tracking",
                getenv("TRACKING_NODE_URL", "http://tracking-node:8080"), null));
        LOG.info("Nodos periféricos iniciales cargados desde el entorno.");
    }

    private static PeripheralNode node(PeripheralNodeKind kind, String name, String url, String apiKey) {
        PeripheralNode node = new PeripheralNode();
        node.setKind(kind);
        node.setName(name);
        node.setBaseUrl(url);
        node.setApiKey(apiKey);
        node.setEnabled(true);
        return node;
    }

    private static String getenv(String name, String fallback) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            return fallback;
        }
        return value.trim();
    }
}
