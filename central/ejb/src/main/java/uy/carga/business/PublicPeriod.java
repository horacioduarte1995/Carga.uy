package uy.carga.business;

import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Ventana del listado público. El gráfico corta el mismo rango: semanas en el último mes,
 * meses en los últimos 12 y años en los últimos 5.
 */
public record PublicPeriod(String id, LocalDate from, LocalDate to, Grain grain, LocalDate today) {

    public static final ZoneId URUGUAY = ZoneId.of("America/Montevideo");

    public enum Grain {
        WEEK, MONTH, YEAR
    }

    public static PublicPeriod resolve(String raw, LocalDate today) {
        String id = raw == null ? "" : raw.trim().toLowerCase();
        return switch (id) {
            case "month", "mes" -> new PublicPeriod("month", today.minusMonths(1).plusDays(1), today, Grain.WEEK, today);
            case "five", "5" -> new PublicPeriod("five", LocalDate.of(today.getYear() - 4, 1, 1), today, Grain.YEAR, today);
            default -> new PublicPeriod("twelve", today.withDayOfMonth(1).minusMonths(11), today, Grain.MONTH, today);
        };
    }

    public String grainName() {
        return switch (grain) {
            case WEEK -> "week";
            case MONTH -> "month";
            case YEAR -> "year";
        };
    }
}
