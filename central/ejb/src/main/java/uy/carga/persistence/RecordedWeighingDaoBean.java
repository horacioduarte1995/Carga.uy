package uy.carga.persistence;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import java.time.Instant;
import java.util.List;
import uy.carga.domain.RecordedWeighing;

@Stateless
public class RecordedWeighingDaoBean implements RecordedWeighingDaoLocal {

    @PersistenceContext(unitName = "centralPersistenceUnit")
    private EntityManager em;

    @Override
    public void save(RecordedWeighing weighing) {
        RecordedWeighing existing = em.find(RecordedWeighing.class, weighing.getId());
        if (existing == null) {
            em.persist(weighing);
            return;
        }
        existing.setLicensePlate(weighing.getLicensePlate());
        existing.setTollStation(weighing.getTollStation());
        existing.setMeasuredAt(weighing.getMeasuredAt());
        existing.setGrossWeightKg(weighing.getGrossWeightKg());
        if (weighing.getWaybillId() != null) {
            existing.setWaybillId(weighing.getWaybillId());
        }
    }

    @Override
    public List<RecordedWeighing> search(String platePattern, Instant fromInclusive, Instant toExclusive,
                                         Long waybillId, int offset, int limit) {
        TypedQuery<RecordedWeighing> query = em.createQuery(
                "SELECT r FROM RecordedWeighing r" + where(platePattern, fromInclusive, toExclusive, waybillId)
                        + " ORDER BY r.measuredAt DESC, r.id",
                RecordedWeighing.class);
        bind(query, platePattern, fromInclusive, toExclusive, waybillId);
        query.setFirstResult(Math.max(offset, 0));
        query.setMaxResults(limit);
        return query.getResultList();
    }

    @Override
    public long count(String platePattern, Instant fromInclusive, Instant toExclusive, Long waybillId) {
        TypedQuery<Long> query = em.createQuery(
                "SELECT COUNT(r) FROM RecordedWeighing r" + where(platePattern, fromInclusive, toExclusive, waybillId),
                Long.class);
        bind(query, platePattern, fromInclusive, toExclusive, waybillId);
        return query.getSingleResult();
    }

    private static String where(String platePattern, Instant fromInclusive, Instant toExclusive, Long waybillId) {
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        if (platePattern != null) {
            where.append(" AND UPPER(r.licensePlate) LIKE :plate");
        }
        if (fromInclusive != null) {
            where.append(" AND r.measuredAt >= :from");
        }
        if (toExclusive != null) {
            where.append(" AND r.measuredAt < :to");
        }
        if (waybillId != null) {
            where.append(" AND r.waybillId = :waybillId");
        }
        return where.toString();
    }

    private static void bind(TypedQuery<?> query, String platePattern, Instant fromInclusive, Instant toExclusive,
                             Long waybillId) {
        if (platePattern != null) {
            query.setParameter("plate", platePattern);
        }
        if (fromInclusive != null) {
            query.setParameter("from", fromInclusive);
        }
        if (toExclusive != null) {
            query.setParameter("to", toExclusive);
        }
        if (waybillId != null) {
            query.setParameter("waybillId", waybillId);
        }
    }
}
