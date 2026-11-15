package uy.carga.business;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import uy.carga.business.dto.PublicStatisticsView;

/**
 * Umbral de agregación del listado público (AC020): k = 5 empresas distintas.
 * El corte fino es rubro + tipo de carga. Un corte con menos de k empresas se tira entero,
 * y el rubro o el tipo de carga se arma solo con los cortes que sí pasan. Así el total
 * publicado no incluye lo suprimido y no se lo puede recuperar restando.
 */
public final class PublicAggregate {

    public static final int THRESHOLD = 5;

    private static final String[] MONTHS = {
            "ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "set", "oct", "nov", "dic"
    };

    /** Una empresa dentro de un rubro y un tipo de carga, en un día. El id no sale del servidor. */
    public record Contribution(String industry, String cargoType, long companyId, long trips, BigDecimal volume,
                               LocalDate day) {

        public Contribution(String industry, String cargoType, long companyId, long trips, BigDecimal volume) {
            this(industry, cargoType, companyId, trips, volume, null);
        }
    }

    private PublicAggregate() {
    }

    public static PublicStatisticsView of(List<Contribution> contributions, String industry, String cargoType) {
        return of(contributions, industry, cargoType, null);
    }

    public static PublicStatisticsView of(List<Contribution> contributions, String industry, String cargoType,
                                          PublicPeriod period) {
        String industryFilter = blankToNull(industry);
        String cargoFilter = blankToNull(cargoType);
        Map<Key, Cell> cells = new LinkedHashMap<>();
        if (contributions != null) {
            for (Contribution row : contributions) {
                if (row == null || row.industry() == null || row.cargoType() == null) {
                    continue;
                }
                if (industryFilter != null && !industryFilter.equalsIgnoreCase(row.industry())) {
                    continue;
                }
                if (cargoFilter != null && !cargoFilter.equalsIgnoreCase(row.cargoType())) {
                    continue;
                }
                if (period != null && (row.day() == null || row.day().isBefore(period.from()) || row.day().isAfter(period.to()))) {
                    continue;
                }
                cells.computeIfAbsent(new Key(row.industry(), row.cargoType()), key -> new Cell(row.industry(), row.cargoType()))
                        .add(row);
            }
        }
        List<Cell> published = new ArrayList<>();
        for (Cell cell : cells.values()) {
            if (cell.companies.size() >= THRESHOLD) {
                published.add(cell);
            }
        }
        List<PublicStatisticsView.Row> byIndustry = rollup(published, true);
        List<PublicStatisticsView.Row> byCargo = rollup(published, false);
        List<PublicStatisticsView.Bucket> byTime = series(contributions, industryFilter, cargoFilter, published, period);
        return new PublicStatisticsView(THRESHOLD, industryFilter, cargoFilter, !byIndustry.isEmpty() || !byCargo.isEmpty(),
                byIndustry, byCargo, List.of(), List.of(),
                period == null ? null : period.id(),
                period == null ? null : period.grainName(),
                period == null ? null : period.from(),
                period == null ? null : period.to(),
                byTime);
    }

    private static List<PublicStatisticsView.Row> rollup(List<Cell> cells, boolean byIndustry) {
        Map<String, Cell> grouped = new LinkedHashMap<>();
        for (Cell cell : cells) {
            String label = byIndustry ? cell.industry : cell.cargoType;
            grouped.computeIfAbsent(label, key -> new Cell(byIndustry ? label : null, byIndustry ? null : label)).merge(cell);
        }
        return grouped.values().stream()
                .filter(cell -> cell.companies.size() >= THRESHOLD)
                .sorted(Comparator.comparing(cell -> byIndustry ? cell.industry : cell.cargoType,
                        String.CASE_INSENSITIVE_ORDER))
                .map(cell -> new PublicStatisticsView.Row(byIndustry ? cell.industry : cell.cargoType,
                        cell.companies.size(), cell.trips, cell.volume))
                .toList();
    }

    private static List<PublicStatisticsView.Bucket> series(List<Contribution> contributions, String industryFilter,
                                                            String cargoFilter, List<Cell> published, PublicPeriod period) {
        if (period == null) {
            return List.of();
        }
        Set<Key> keys = new HashSet<>();
        for (Cell cell : published) {
            keys.add(new Key(cell.industry, cell.cargoType));
        }
        Map<LocalDate, BucketAcc> buckets = new LinkedHashMap<>();
        for (LocalDate start : bucketStarts(period)) {
            buckets.put(start, new BucketAcc(start, period));
        }
        if (contributions != null) {
            for (Contribution row : contributions) {
                if (row == null || row.day() == null || row.industry() == null || row.cargoType() == null) {
                    continue;
                }
                if (row.day().isBefore(period.from()) || row.day().isAfter(period.to())) {
                    continue;
                }
                if (industryFilter != null && !industryFilter.equalsIgnoreCase(row.industry())) {
                    continue;
                }
                if (cargoFilter != null && !cargoFilter.equalsIgnoreCase(row.cargoType())) {
                    continue;
                }
                if (!keys.contains(new Key(row.industry(), row.cargoType()))) {
                    continue;
                }
                LocalDate start = bucketStart(row.day(), period.grain());
                BucketAcc bucket = buckets.get(start);
                if (bucket != null) {
                    bucket.add(row);
                }
            }
        }
        List<PublicStatisticsView.Bucket> result = new ArrayList<>();
        for (BucketAcc bucket : buckets.values()) {
            result.add(bucket.toBucket());
        }
        return result;
    }

    private static List<LocalDate> bucketStarts(PublicPeriod period) {
        List<LocalDate> starts = new ArrayList<>();
        switch (period.grain()) {
            case WEEK -> {
                LocalDate cursor = period.from().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                LocalDate last = period.to().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                while (!cursor.isAfter(last)) {
                    starts.add(cursor);
                    cursor = cursor.plusWeeks(1);
                }
            }
            case MONTH -> {
                YearMonth cursor = YearMonth.from(period.from());
                YearMonth last = YearMonth.from(period.to());
                while (!cursor.isAfter(last)) {
                    starts.add(cursor.atDay(1));
                    cursor = cursor.plusMonths(1);
                }
            }
            case YEAR -> {
                for (int year = period.from().getYear(); year <= period.to().getYear(); year++) {
                    starts.add(LocalDate.of(year, 1, 1));
                }
            }
        }
        return starts;
    }

    private static LocalDate bucketStart(LocalDate day, PublicPeriod.Grain grain) {
        return switch (grain) {
            case WEEK -> day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            case MONTH -> day.withDayOfMonth(1);
            case YEAR -> LocalDate.of(day.getYear(), 1, 1);
        };
    }

    private static String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private record Key(String industry, String cargoType) {
    }

    private static final class Cell {
        private final String industry;
        private final String cargoType;
        private final Set<Long> companies = new HashSet<>();
        private long trips;
        private BigDecimal volume = BigDecimal.ZERO;

        private Cell(String industry, String cargoType) {
            this.industry = industry;
            this.cargoType = cargoType;
        }

        private void add(Contribution row) {
            companies.add(row.companyId());
            trips += row.trips();
            if (row.volume() != null) {
                volume = volume.add(row.volume());
            }
        }

        private void merge(Cell other) {
            companies.addAll(other.companies);
            trips += other.trips;
            volume = volume.add(other.volume);
        }
    }

    private static final class BucketAcc {
        private final LocalDate start;
        private final PublicPeriod period;
        private final Set<Long> companies = new HashSet<>();
        private long trips;

        private BucketAcc(LocalDate start, PublicPeriod period) {
            this.start = start;
            this.period = period;
        }

        private void add(Contribution row) {
            companies.add(row.companyId());
            trips += row.trips();
        }

        private PublicStatisticsView.Bucket toBucket() {
            boolean open = contains(period.today());
            if (companies.size() < THRESHOLD) {
                return new PublicStatisticsView.Bucket(label(), 0, false, open);
            }
            return new PublicStatisticsView.Bucket(label(), trips, true, open);
        }

        private boolean contains(LocalDate day) {
            return switch (period.grain()) {
                case WEEK -> !day.isBefore(start) && !day.isAfter(start.plusDays(6));
                case MONTH -> YearMonth.from(day).equals(YearMonth.from(start));
                case YEAR -> day.getYear() == start.getYear();
            };
        }

        private String label() {
            return switch (period.grain()) {
                case WEEK -> start.getDayOfMonth() + " " + MONTHS[start.getMonthValue() - 1];
                case MONTH -> MONTHS[start.getMonthValue() - 1];
                case YEAR -> Integer.toString(start.getYear());
            };
        }
    }
}
