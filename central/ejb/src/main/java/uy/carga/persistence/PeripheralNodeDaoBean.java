package uy.carga.persistence;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import uy.carga.domain.PeripheralNode;
import uy.carga.domain.PeripheralNodeKind;

@Stateless
public class PeripheralNodeDaoBean implements PeripheralNodeDaoLocal {

    @PersistenceContext(unitName = "centralPersistenceUnit")
    private EntityManager em;

    @Override
    public List<PeripheralNode> list() {
        return em.createQuery("SELECT n FROM PeripheralNode n ORDER BY n.kind, n.name", PeripheralNode.class)
                .getResultList();
    }

    @Override
    public PeripheralNode find(Long id) {
        return id == null ? null : em.find(PeripheralNode.class, id);
    }

    @Override
    public PeripheralNode save(PeripheralNode node) {
        return em.merge(node);
    }

    @Override
    public void delete(PeripheralNode node) {
        PeripheralNode managed = em.contains(node) ? node : em.merge(node);
        em.remove(managed);
    }

    @Override
    public long count() {
        Long count = em.createQuery("SELECT COUNT(n) FROM PeripheralNode n", Long.class).getSingleResult();
        return count == null ? 0 : count;
    }

    @Override
    public PeripheralNode firstEnabled(PeripheralNodeKind kind) {
        List<PeripheralNode> found = em.createQuery(
                        "SELECT n FROM PeripheralNode n WHERE n.kind = :kind AND n.enabled = true ORDER BY n.id",
                        PeripheralNode.class)
                .setParameter("kind", kind)
                .setMaxResults(1)
                .getResultList();
        return found.isEmpty() ? null : found.get(0);
    }
}
