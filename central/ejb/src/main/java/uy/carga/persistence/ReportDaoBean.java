package uy.carga.persistence;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import uy.carga.business.dto.Granularity;
import uy.carga.business.dto.ReportFilter;
import uy.carga.business.dto.ReportSummary;
import uy.carga.domain.InspectionCaseStatus;
import uy.carga.domain.Vehicle;
import uy.carga.domain.ViolationType;
import uy.carga.domain.WaybillStatus;

/**
 * Agregaciones del reporte (RF-11). Solo lee.
 *
 * - Viajes y volumen cuentan las guías en REPORTED_WAYBILL_STATUS, filtradas por tripDate.
 * - Las infracciones se filtran por detectedAt, en días de Uruguay, y por la empresa del caso.
 *   Con guía se filtran también por la carga y el departamento de origen de la guía.
 *   Sin guía no hay carga ni departamento: con esos filtros ese bloque queda en cero.
 */
@Stateless
public class ReportDaoBean implements ReportDaoLocal {

    /** Único estado de guía que cuenta como viaje realizado. */
    static final WaybillStatus REPORTED_WAYBILL_STATUS = WaybillStatus.FINISHED;

    private static final ZoneId URUGUAY = ZoneId.of("America/Montevideo");

    private static final int RATE_SCALE = 4;

    @PersistenceContext(unitName = "centralPersistenceUnit")
    private EntityManager em;

    @Override
    public ReportSummary.EnabledTotals enabledTotals(LocalDate today) {
        return enabledTotals(today, null);
    }

    @Override
    public ReportSummary.EnabledTotals enabledTotals(LocalDate today, Long companyId) {
        List<Vehicle> enabled = em.createQuery("""
                        select v from Vehicle v join fetch v.company
                        where v.pncValidUntil >= :today and v.itvValidUntil >= :today
                        order by v.company.name, v.licensePlate
                        """, Vehicle.class)
                .setParameter("today", today)
                .getResultList();
        List<ReportSummary.EnabledVehicle> vehicles = new ArrayList<>();
        Map<Long, ReportSummary.EnabledCompany> companies = new LinkedHashMap<>();
        for (Vehicle vehicle : enabled) {
            vehicles.add(new ReportSummary.EnabledVehicle(vehicle.getId(), vehicle.getCompany().getId(),
                    vehicle.getLicensePlate(), vehicle.getCompany().getName(), vehicle.getPncValidUntil(),
                    vehicle.getItvValidUntil()));
            companies.merge(vehicle.getCompany().getId(),
                    new ReportSummary.EnabledCompany(vehicle.getCompany().getId(), vehicle.getCompany().getName(), 1),
                    (current, added) -> new ReportSummary.EnabledCompany(current.id(), current.name(),
                            current.vehicles() + added.vehicles()));
        }
        List<ReportSummary.EnabledVehicle> rows = companyId == null
                ? vehicles
                : vehicles.stream().filter(vehicle -> companyId.equals(vehicle.companyId())).toList();
        return new ReportSummary.EnabledTotals(companies.size(), vehicles.size(),
                List.copyOf(companies.values()), List.copyOf(rows));
    }

    @Override
    public List<ReportSummary.TripsInPeriod> tripsByPeriod(ReportFilter filter, Granularity granularity) {
        String period = period(granularity);
        Query query = em.createQuery("select " + period + ", count(w) from Waybill w"
                + waybillWhere(filter) + " group by " + period + " order by " + period);
        bindWaybill(query, filter);
        List<ReportSummary.TripsInPeriod> trips = new ArrayList<>();
        for (Object row : query.getResultList()) {
            Object[] columns = (Object[]) row;
            trips.add(new ReportSummary.TripsInPeriod((LocalDate) columns[0], (Long) columns[1]));
        }
        return trips;
    }

    @Override
    public List<ReportSummary.IndustryVolume> volumeByIndustry(ReportFilter filter) {
        Query query = em.createQuery("select i.id, i.name, sum(w.volume) from Waybill w join w.industry i"
                + waybillWhere(filter) + " group by i.id, i.name order by i.name");
        bindWaybill(query, filter);
        List<ReportSummary.IndustryVolume> volumes = new ArrayList<>();
        for (Object row : query.getResultList()) {
            Object[] columns = (Object[]) row;
            volumes.add(new ReportSummary.IndustryVolume((Long) columns[0], (String) columns[1],
                    (BigDecimal) columns[2]));
        }
        return volumes;
    }

    @Override
    public ReportSummary.Infractions infractions(ReportFilter filter) {
        ReportSummary.InfractionBlock withWaybill = infractionBlock(true, filter);
        ReportSummary.InfractionBlock withoutWaybill = infractionBlock(false, filter);
        ReportSummary.InfractionBlock total = filter.hasCargoOrLocationFilter()
                ? null
                : sum(withWaybill, withoutWaybill);
        return new ReportSummary.Infractions(withWaybill, withoutWaybill, total);
    }

    // date_trunc de PostgreSQL, que devuelve el primer instante del día, la semana (lunes) o el mes
    private static String period(Granularity granularity) {
        return "cast(function('date_trunc', '" + granularity.unit()
                + "', cast(w.tripDate as LocalDateTime)) as LocalDate)";
    }

    private static String waybillWhere(ReportFilter filter) {
        StringBuilder where = new StringBuilder(" where w.status = :status");
        if (filter.cargoTypeId() != null) {
            where.append(" and w.cargoType.id = :cargoTypeId");
        }
        if (filter.department() != null) {
            where.append(" and w.originLocality.department = :department");
        }
        if (filter.companyId() != null) {
            where.append(" and w.company.id = :companyId");
        }
        if (filter.from() != null) {
            where.append(" and w.tripDate >= :from");
        }
        if (filter.to() != null) {
            where.append(" and w.tripDate <= :to");
        }
        return where.toString();
    }

    private static void bindWaybill(Query query, ReportFilter filter) {
        query.setParameter("status", REPORTED_WAYBILL_STATUS);
        if (filter.cargoTypeId() != null) {
            query.setParameter("cargoTypeId", filter.cargoTypeId());
        }
        if (filter.department() != null) {
            query.setParameter("department", filter.department());
        }
        if (filter.companyId() != null) {
            query.setParameter("companyId", filter.companyId());
        }
        if (filter.from() != null) {
            query.setParameter("from", filter.from());
        }
        if (filter.to() != null) {
            query.setParameter("to", filter.to());
        }
    }

    private ReportSummary.InfractionBlock infractionBlock(boolean withWaybill, ReportFilter filter) {
        // Viaje sin guía no tiene carga ni departamento. Mostrar el total haría parecer que entra en el filtro.
        if (!withWaybill && filter.hasCargoOrLocationFilter()) {
            return block(new EnumMap<>(ViolationType.class), 0);
        }
        StringBuilder jpql = new StringBuilder("select c.type, c.status, count(c) from InspectionCase c"
                + " where c.detectedAt is not null and c.waybill is " + (withWaybill ? "not null" : "null"));
        if (filter.companyId() != null) {
            jpql.append(" and c.company.id = :companyId");
        }
        if (withWaybill && filter.cargoTypeId() != null) {
            jpql.append(" and c.waybill.cargoType.id = :cargoTypeId");
        }
        if (withWaybill && filter.department() != null) {
            jpql.append(" and c.waybill.originLocality.department = :department");
        }
        if (filter.from() != null) {
            jpql.append(" and c.detectedAt >= :from");
        }
        if (filter.to() != null) {
            jpql.append(" and c.detectedAt < :toExclusive");
        }
        jpql.append(" group by c.type, c.status");
        Query query = em.createQuery(jpql.toString());
        if (withWaybill && filter.cargoTypeId() != null) {
            query.setParameter("cargoTypeId", filter.cargoTypeId());
        }
        if (withWaybill && filter.department() != null) {
            query.setParameter("department", filter.department());
        }
        if (filter.companyId() != null) {
            query.setParameter("companyId", filter.companyId());
        }
        if (filter.from() != null) {
            query.setParameter("from", filter.from().atStartOfDay(URUGUAY).toInstant());
        }
        if (filter.to() != null) {
            // El rango es inclusivo: llega hasta el inicio del día siguiente, sin incluirlo
            Instant toExclusive = filter.to().plusDays(1).atStartOfDay(URUGUAY).toInstant();
            query.setParameter("toExclusive", toExclusive);
        }

        Map<ViolationType, Long> byType = new EnumMap<>(ViolationType.class);
        for (ViolationType type : ViolationType.values()) {
            byType.put(type, 0L);
        }
        long confirmed = 0;
        for (Object row : query.getResultList()) {
            Object[] columns = (Object[]) row;
            long count = (Long) columns[2];
            byType.merge((ViolationType) columns[0], count, Long::sum);
            if (columns[1] == InspectionCaseStatus.CONFIRMADA) {
                confirmed += count;
            }
        }
        return block(byType, confirmed);
    }

    private static ReportSummary.InfractionBlock sum(ReportSummary.InfractionBlock first,
                                                     ReportSummary.InfractionBlock second) {
        Map<ViolationType, Long> byType = new EnumMap<>(ViolationType.class);
        for (ReportSummary.InfractionBlock block : List.of(first, second)) {
            for (ReportSummary.TypeCount count : block.byType()) {
                byType.merge(count.type(), count.count(), Long::sum);
            }
        }
        return block(byType, first.confirmed() + second.confirmed());
    }

    private static ReportSummary.InfractionBlock block(Map<ViolationType, Long> byType, long confirmed) {
        List<ReportSummary.TypeCount> counts = new ArrayList<>();
        long detected = 0;
        for (ViolationType type : ViolationType.values()) {
            long count = byType.getOrDefault(type, 0L);
            counts.add(new ReportSummary.TypeCount(type, count));
            detected += count;
        }
        return new ReportSummary.InfractionBlock(List.copyOf(counts), detected, confirmed, rate(confirmed, detected));
    }

    // Sin casos detectados no hay división: la tasa es 0
    static BigDecimal rate(long confirmed, long detected) {
        if (detected == 0) {
            return BigDecimal.ZERO.setScale(RATE_SCALE);
        }
        return BigDecimal.valueOf(confirmed).divide(BigDecimal.valueOf(detected), RATE_SCALE, RoundingMode.HALF_UP);
    }
}
