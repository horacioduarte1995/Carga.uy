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
