package uy.carga.business.dto;

import jakarta.json.bind.annotation.JsonbProperty;
import java.time.Instant;

public class DeviationView {

    private final double latitude;
    private final double longitude;
    private final Instant measuredAt;
    private final double meters;

    public DeviationView(double latitude, double longitude, Instant measuredAt, double meters) {
        this.latitude = latitude;
        this.longitude = longitude;
        this.measuredAt = measuredAt;
        this.meters = meters;
    }

    @JsonbProperty("latitud")
    public double getLatitude() {
        return latitude;
    }

    @JsonbProperty("longitud")
    public double getLongitude() {
        return longitude;
    }

    @JsonbProperty("hora")
    public Instant getMeasuredAt() {
        return measuredAt;
    }

    @JsonbProperty("metros")
    public double getMeters() {
        return meters;
    }
}
