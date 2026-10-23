package uy.carga.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;

/**
 * Evento registrado en el teléfono. El id lo crea el dispositivo y es la clave:
 * un reenvío choca con esta fila y no se vuelve a aplicar.
 */
@Getter
@Setter
@Entity
@Table(name = "trip_event")
public class TripEvent {

    @Id
    @Column(length = 36)
    private String id;

    @Column(name = "waybill_id", nullable = false)
    private Long waybillId;

    @Column(name = "driver_id", nullable = false)
    private Long driverId;

    @Column(name = "known_trip_version", nullable = false)
    private int knownTripVersion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TripEventType type;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    private Double latitude;

    private Double longitude;

    @Column(length = 500)
    private String description;

    @Column(name = "has_photo", nullable = false)
    private boolean hasPhoto;

    @Column(name = "photo")
    private byte[] photo;
}
