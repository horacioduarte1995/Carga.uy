package uy.carga.business.dto;

import jakarta.json.bind.annotation.JsonbProperty;
import java.time.Instant;
import java.time.LocalDate;
import uy.carga.domain.WaybillStatus;

/** Un viaje del listado del funcionario. */
public class TripSummary {

    private final Long id;
    private final WaybillStatus status;
    private final LocalDate tripDate;
    private final String origin;
    private final String destination;
    private final Long companyId;
    private final String companyName;
    private final String licensePlate;
    private final Double latitude;
    private final Double longitude;
    private final Instant lastPositionAt;
    private final boolean weighingsStale;

    public TripSummary(Long id, WaybillStatus status, LocalDate tripDate, String origin, String destination,
                       Long companyId, String companyName, String licensePlate, Double latitude, Double longitude,
                       Instant lastPositionAt, boolean weighingsStale) {
        this.id = id;
        this.status = status;
        this.tripDate = tripDate;
        this.origin = origin;
        this.destination = destination;
        this.companyId = companyId;
        this.companyName = companyName;
        this.licensePlate = licensePlate;
        this.latitude = latitude;
        this.longitude = longitude;
        this.lastPositionAt = lastPositionAt;
        this.weighingsStale = weighingsStale;
    }

    public Long getId() {
        return id;
    }

    @JsonbProperty("estado")
    public WaybillStatus getStatus() {
        return status;
    }

    @JsonbProperty("fecha")
    public LocalDate getTripDate() {
        return tripDate;
    }

    @JsonbProperty("origen")
    public String getOrigin() {
        return origin;
    }

    @JsonbProperty("destino")
    public String getDestination() {
        return destination;
    }

    @JsonbProperty("empresaId")
    public Long getCompanyId() {
        return companyId;
    }

    @JsonbProperty("empresa")
    public String getCompanyName() {
        return companyName;
    }

    @JsonbProperty("matricula")
    public String getLicensePlate() {
        return licensePlate;
    }

    @JsonbProperty("latitud")
    public Double getLatitude() {
        return latitude;
    }

    @JsonbProperty("longitud")
    public Double getLongitude() {
        return longitude;
    }

    @JsonbProperty("ultimaPosicion")
    public Instant getLastPositionAt() {
        return lastPositionAt;
    }

    @JsonbProperty("pesajesDesactualizados")
    public boolean isWeighingsStale() {
        return weighingsStale;
    }
}
