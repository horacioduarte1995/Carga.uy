package uy.carga.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;

/**
 * Parámetros de fiscalización guardados en base, para cambiarlos sin redeploy.
 * Hay una sola fila, con {@link #ID}. El plazo en días no está fijo en el código:
 * lo carga el seed de desarrollo.
 *
 * Las tolerancias del CUC-02 las cambia el administrador desde el backoffice (RF-14) y el
 * motor las lee en cada hecho. El default de la columna permite crearlas en una base que ya
 * tiene la fila.
 */
@Entity
@Table(name = "inspection_parameter")
public class InspectionParameter implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final long ID = 1L;

    // Los mismos que el seed y que los defaults de las columnas
    public static final int DEFAULT_DEFENSE_DEADLINE_DAYS = 10;
    // Absorbe el error de la balanza
    public static final double DEFAULT_EXCESS_WEIGHT_TOLERANCE_PERCENT = 5;
    // Absorbe el error del GPS sin marcar un carril paralelo
    public static final double DEFAULT_ROUTE_DEVIATION_TOLERANCE_METERS = 500;

    @Id
    private Long id;

    @Column(name = "defense_deadline_days", nullable = false)
    private int defenseDeadlineDays;

    /** Porcentaje sobre el peso del vehículo más su capacidad declarada. */
    @Column(name = "excess_weight_tolerance_percent", nullable = false, columnDefinition = "double precision default 5")
    private double excessWeightTolerancePercent = DEFAULT_EXCESS_WEIGHT_TOLERANCE_PERCENT;

    /** Metros desde la ruta prevista de la Guía. */
    @Column(name = "route_deviation_tolerance_meters", nullable = false, columnDefinition = "double precision default 500")
    private double routeDeviationToleranceMeters = DEFAULT_ROUTE_DEVIATION_TOLERANCE_METERS;

    /** El administrador que los cambió por última vez; vacío si nunca se cambiaron. */
    @Column(name = "updated_by", length = 100)
    private String updatedBy;

    @Column(name = "updated_at")
    private Instant updatedAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public int getDefenseDeadlineDays() {
        return defenseDeadlineDays;
    }

    public void setDefenseDeadlineDays(int defenseDeadlineDays) {
        this.defenseDeadlineDays = defenseDeadlineDays;
    }

    public double getExcessWeightTolerancePercent() {
        return excessWeightTolerancePercent;
    }

    public void setExcessWeightTolerancePercent(double excessWeightTolerancePercent) {
        this.excessWeightTolerancePercent = excessWeightTolerancePercent;
    }

    public double getRouteDeviationToleranceMeters() {
        return routeDeviationToleranceMeters;
    }

    public void setRouteDeviationToleranceMeters(double routeDeviationToleranceMeters) {
        this.routeDeviationToleranceMeters = routeDeviationToleranceMeters;
    }

    public String getUpdatedBy() {
        return updatedBy;
    }

    public void setUpdatedBy(String updatedBy) {
        this.updatedBy = updatedBy;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
