package uy.carga.persistence;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import uy.carga.domain.Waybill;
import uy.carga.domain.WaybillStatus;

@Stateless
public class WaybillDaoBean implements WaybillDaoLocal {

    @PersistenceContext(unitName = "centralPersistenceUnit")
    private EntityManager em;

    @Override
    public Waybill save(Waybill waybill) {
        em.persist(waybill);
        em.flush();
        return waybill;
    }

    @Override
    public Waybill update(Waybill waybill) {
        return em.merge(waybill);
    }

    @Override
    public Waybill find(Long id) {
        return em.find(Waybill.class, id);
    }

    @Override
    public List<Waybill> listByCompany(Long companyId) {
        return em.createQuery(
                        "SELECT w FROM Waybill w WHERE w.company.id = :companyId ORDER BY w.createdAt DESC",
                        Waybill.class)
                .setParameter("companyId", companyId)
                .getResultList();
    }

    @Override
    public List<Waybill> pendingGeocodes() {
        return em.createQuery("""
                        SELECT w FROM Waybill w
                        WHERE w.originLatitude IS NULL OR w.destinationLatitude IS NULL
                        ORDER BY w.id
                        """, Waybill.class)
                .setMaxResults(2)
                .getResultList();
    }

    @Override
    public List<Waybill> pendingRoutes() {
        return em.createQuery("""
                        SELECT w FROM Waybill w
                        WHERE w.vehicle IS NOT NULL
                          AND w.originLatitude IS NOT NULL
                          AND w.destinationLatitude IS NOT NULL
                          AND w.plannedRoute IS NULL
                        ORDER BY w.id
                        """, Waybill.class)
                .setMaxResults(5)
                .getResultList();
    }

    @Override
    public List<Waybill> pendingWeighings() {
        return em.createQuery("""
                        SELECT w FROM Waybill w
                        WHERE w.weighingPending = true
                          AND w.vehicle IS NOT NULL
                        ORDER BY w.id
                        """, Waybill.class)
                .setMaxResults(10)
                .getResultList();
    }

    @Override
    public List<Waybill> listAssignedToDriver(Long driverId) {
        return em.createQuery(
                        "SELECT w FROM Waybill w WHERE w.driver.id = :driverId "
                                + "AND w.status IN :statuses ORDER BY w.tripDate",
                        Waybill.class)
                .setParameter("driverId", driverId)
                .setParameter("statuses", List.of(WaybillStatus.ASSIGNED, WaybillStatus.IN_PROGRESS))
                .getResultList();
    }
}
