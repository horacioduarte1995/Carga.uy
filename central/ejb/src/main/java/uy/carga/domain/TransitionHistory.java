package uy.carga.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import org.hibernate.annotations.Immutable;

/**
 * Transición ya ocurrida. No se edita: {@code @Immutable} y el repositorio no actualiza ni borra.
 */
@Entity
@Immutable
@Table(name = "transition_history")
public class TransitionHistory implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "case_id", nullable = false)
    private InspectionCase inspectionCase;

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_status", nullable = false, length = 40)
    private InspectionCaseStatus previousStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", nullable = false, length = 40)
    private InspectionCaseStatus newStatus;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @Column(nullable = false, length = 120)
    private String actor;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public InspectionCase getInspectionCase() {
        return inspectionCase;
    }

    public void setInspectionCase(InspectionCase inspectionCase) {
        this.inspectionCase = inspectionCase;
    }

    public InspectionCaseStatus getPreviousStatus() {
        return previousStatus;
    }

    public void setPreviousStatus(InspectionCaseStatus previousStatus) {
        this.previousStatus = previousStatus;
    }

    public InspectionCaseStatus getNewStatus() {
        return newStatus;
    }

    public void setNewStatus(InspectionCaseStatus newStatus) {
        this.newStatus = newStatus;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public void setOccurredAt(Instant occurredAt) {
        this.occurredAt = occurredAt;
    }

    public String getActor() {
        return actor;
    }

    public void setActor(String actor) {
        this.actor = actor;
    }
}
