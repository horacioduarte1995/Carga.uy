package uy.carga.persistence;

import java.time.LocalDate;
import uy.carga.domain.WaybillStatus;

/** Una fila del listado de viajes. La arma la consulta, no es una tabla. */
public final class TripRow {

    private final Long id;
    private final WaybillStatus status;
    private final LocalDate tripDate;
    private final String origin;
    private final String destination;
    private final Long companyId;
    private final String companyName;
    private final String publicName;
    private final String licensePlate;
    private final boolean weighingPending;
    private final boolean weighingStale;
    private final Double tareWeightKg;
    private final Double loadCapacityKg;

    public TripRow(Long id, WaybillStatus status, LocalDate tripDate, String origin, String destination,
                   Long companyId, String companyName, String publicName, String licensePlate,
                   boolean weighingPending, boolean weighingStale, Double tareWeightKg, Double loadCapacityKg) {
        this.id = id;
        this.status = status;
        this.tripDate = tripDate;
        this.origin = origin;
        this.destination = destination;
        this.companyId = companyId;
        this.companyName = companyName;
        this.publicName = publicName;
        this.licensePlate = licensePlate;
        this.weighingPending = weighingPending;
        this.weighingStale = weighingStale;
        this.tareWeightKg = tareWeightKg;
        this.loadCapacityKg = loadCapacityKg;
    }

    public Long getId() {
        return id;
    }

    public WaybillStatus getStatus() {
        return status;
    }

    public LocalDate getTripDate() {
        return tripDate;
    }

    public String getOrigin() {
        return origin;
    }

    public String getDestination() {
        return destination;
    }

    public Long getCompanyId() {
        return companyId;
    }

    public String getCompanyName() {
        return companyName;
    }

    public String getPublicName() {
        return publicName;
    }

    public String getLicensePlate() {
        return licensePlate;
    }

    public boolean isWeighingPending() {
        return weighingPending;
    }

    public boolean isWeighingStale() {
        return weighingStale;
    }

    public Double getTareWeightKg() {
        return tareWeightKg;
    }

    public Double getLoadCapacityKg() {
        return loadCapacityKg;
    }
}
