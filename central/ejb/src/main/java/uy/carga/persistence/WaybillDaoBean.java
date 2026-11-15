package uy.carga.persistence;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import java.time.LocalDate;
import java.util.Collection;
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

    private static final String TRIP_FROM = """
            FROM Waybill w
            JOIN w.company c
            LEFT JOIN w.vehicle v
            """;

    private static final String TRIP_SELECT = """
            SELECT new uy.carga.persistence.TripRow(
                w.id, w.status, w.tripDate, w.origin, w.destination,
                c.id, c.name, c.publicName, v.licensePlate,
                w.weighingPending, w.weighingStale, v.tareWeightKg, v.loadCapacityKg)
            """ + TRIP_FROM;

    @Override
    public List<TripRow> searchTrips(WaybillStatus status, LocalDate from, LocalDate to, Long companyId,
                                     String platePattern, int offset, int limit) {
        TypedQuery<TripRow> query = em.createQuery(
                TRIP_SELECT + tripWhere(from, to, companyId, platePattern) + " ORDER BY w.tripDate DESC, w.id DESC",
                TripRow.class);
        bindTrip(query, status, from, to, companyId, platePattern);
        query.setFirstResult(Math.max(offset, 0));
        query.setMaxResults(limit);
        return query.getResultList();
    }

    @Override
    public long countTrips(WaybillStatus status, LocalDate from, LocalDate to, Long companyId, String platePattern) {
        TypedQuery<Long> query = em.createQuery(
                "SELECT COUNT(w) " + TRIP_FROM + tripWhere(from, to, companyId, platePattern), Long.class);
        bindTrip(query, status, from, to, companyId, platePattern);
        return query.getSingleResult();
    }

    @Override
    public TripRow findTrip(Long id) {
        if (id == null) {
            return null;
        }
        List<TripRow> rows = em.createQuery(TRIP_SELECT + " WHERE w.id = :id", TripRow.class)
                .setParameter("id", id)
                .setMaxResults(1)
                .getResultList();
        return rows.isEmpty() ? null : rows.get(0);
    }

    @Override
    public List<TripRow> findTrips(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return em.createQuery(TRIP_SELECT + " WHERE w.id IN :ids", TripRow.class)
                .setParameter("ids", ids)
                .getResultList();
    }

    @Override
    public List<Waybill> inProgressForWeighing(int limit) {
        int size = limit <= 0 ? 1 : Math.min(limit, 100);
        return em.createQuery("""
                        SELECT w FROM Waybill w
                        JOIN FETCH w.vehicle
                        WHERE w.status = :status AND w.vehicle IS NOT NULL
                        ORDER BY w.id
                        """, Waybill.class)
                .setParameter("status", WaybillStatus.IN_PROGRESS)
                .setMaxResults(size)
                .getResultList();
    }

    private static String tripWhere(LocalDate from, LocalDate to, Long companyId, String platePattern) {
        StringBuilder where = new StringBuilder(" WHERE w.status = :status");
        if (from != null) {
            where.append(" AND w.tripDate >= :from");
        }
        if (to != null) {
            where.append(" AND w.tripDate <= :to");
        }
        if (companyId != null) {
            where.append(" AND c.id = :companyId");
        }
        if (platePattern != null) {
            where.append(" AND UPPER(v.licensePlate) LIKE :plate");
        }
        return where.toString();
    }

    private static void bindTrip(TypedQuery<?> query, WaybillStatus status, LocalDate from, LocalDate to,
                                 Long companyId, String platePattern) {
        query.setParameter("status", status);
        if (from != null) {
            query.setParameter("from", from);
        }
        if (to != null) {
            query.setParameter("to", to);
        }
        if (companyId != null) {
            query.setParameter("companyId", companyId);
        }
        if (platePattern != null) {
            query.setParameter("plate", platePattern);
        }
    }
}
