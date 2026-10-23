package uy.carga.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;

/** Conflicto pendiente porque el teléfono sincronizó eventos de una versión vieja del viaje. */
@Getter
@Setter
@Entity
@Table(name = "trip_conflict")
public class TripConflict {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "waybill_id", nullable = false)
    private Long waybillId;

    @Column(name = "known_version", nullable = false)
    private int knownVersion;

    @Column(name = "current_version", nullable = false)
    private int currentVersion;

    @Column(name = "opened_at", nullable = false)
    private Instant openedAt;

    @Column(nullable = false)
    private boolean open = true;
}
