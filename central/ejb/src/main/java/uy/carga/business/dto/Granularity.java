package uy.carga.business.dto;

/** Cómo se agrupan los viajes por período. unit es el nombre que entiende date_trunc. */
public enum Granularity {
    DAY("day"),
    WEEK("week"),
    MONTH("month");

    private final String unit;

    Granularity(String unit) {
        this.unit = unit;
    }

    public String unit() {
        return unit;
    }
}
