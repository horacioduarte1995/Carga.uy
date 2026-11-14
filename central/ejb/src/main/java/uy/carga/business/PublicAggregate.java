package uy.carga.business;

import java.math.BigDecimal;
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

    /** Una empresa dentro de un rubro y un tipo de carga. El id no sale del servidor. */
    public record Contribution(String industry, String cargoType, long companyId, long trips, BigDecimal volume) {
    }

    private PublicAggregate() {
    }

    public static PublicStatisticsView of(List<Contribution> contributions, String industry, String cargoType) {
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
        return new PublicStatisticsView(THRESHOLD, industryFilter, cargoFilter, !byIndustry.isEmpty() || !byCargo.isEmpty(),
                byIndustry, byCargo);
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
}
