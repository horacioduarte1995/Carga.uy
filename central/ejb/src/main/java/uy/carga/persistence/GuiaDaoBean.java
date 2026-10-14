package uy.carga.persistence;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import uy.carga.domain.Guia;

@Stateless
public class GuiaDaoBean implements GuiaDaoLocal {

    @PersistenceContext(unitName = "centralPersistenceUnit")
    private EntityManager em;

    @Override
    public Guia guardar(Guia guia) {
        em.persist(guia);
        em.flush();
        return guia;
    }

    @Override
    public Guia actualizar(Guia guia) {
        return em.merge(guia);
    }

    @Override
    public Guia find(Long id) {
        return em.find(Guia.class, id);
    }

    @Override
    public List<Guia> listarPorEmpresa(Long empresaId) {
        return em.createQuery(
                        "SELECT g FROM Guia g WHERE g.empresa.id = :empresaId ORDER BY g.fechaCreacion DESC",
                        Guia.class)
                .setParameter("empresaId", empresaId)
                .getResultList();
    }
}
