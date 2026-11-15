package uy.carga.business.dto;

import jakarta.json.bind.annotation.JsonbProperty;
import java.time.Instant;

public class WeighingView {

    private final String id;
    private final String licensePlate;
    private final String tollStation;
    private final Instant measuredAt;
    private final double grossWeightKg;
    private final Boolean excess;
    private final Long waybillId;
    private final boolean stale;

    public WeighingView(String id, String licensePlate, String tollStation, Instant measuredAt, double grossWeightKg,
                        Boolean excess, Long waybillId, boolean stale) {
        this.id = id;
        this.licensePlate = licensePlate;
        this.tollStation = tollStation;
        this.measuredAt = measuredAt;
        this.grossWeightKg = grossWeightKg;
        this.excess = excess;
        this.waybillId = waybillId;
        this.stale = stale;
    }

    public String getId() {
        return id;
    }

    @JsonbProperty("matricula")
    public String getLicensePlate() {
        return licensePlate;
    }

    @JsonbProperty("balanza")
    public String getTollStation() {
        return tollStation;
    }

    @JsonbProperty("fecha")
    public Instant getMeasuredAt() {
        return measuredAt;
    }

    @JsonbProperty("pesoBrutoKg")
    public double getGrossWeightKg() {
        return grossWeightKg;
    }

    /** Null si el vehículo no tiene tara o capacidad declarada. */
    @JsonbProperty("exceso")
    public Boolean getExcess() {
        return excess;
    }

    @JsonbProperty("guiaId")
    public Long getWaybillId() {
        return waybillId;
    }

    @JsonbProperty("desactualizado")
    public boolean isStale() {
        return stale;
    }
}
