package uy.carga.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.LocalDate;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "vehicle", indexes = @Index(name = "vehicle_license_plate", columnList = "license_plate"))
public class Vehicle implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @Column(name = "license_plate", nullable = false, length = 20)
    private String licensePlate;

    /** El default deja que hbm2ddl agregue la columna cuando ya hay vehículos. El seed lo reemplaza. */
    @Column(nullable = false, length = 100, columnDefinition = "varchar(100) default ''")
    private String brand;

    @Column(nullable = false, length = 100, columnDefinition = "varchar(100) default ''")
    private String model;

    @Column(name = "tare_weight_kg", nullable = false, columnDefinition = "double precision default 0")
    private Double tareWeightKg;

    @Column(name = "load_capacity_kg", nullable = false, columnDefinition = "double precision default 0")
    private Double loadCapacityKg;

    @Column(length = 100)
    private String configuration;

    @Column(name = "pnc_number", length = 50)
    private String pncNumber;

    @Column(name = "pnc_valid_until")
    private LocalDate pncValidUntil;

    @Column(name = "itv_valid_until")
    private LocalDate itvValidUntil;

    public boolean isAuthorizedOn(LocalDate tripDate) {
        if (tripDate == null || pncValidUntil == null || itvValidUntil == null) {
            return false;
        }
        return !pncValidUntil.isBefore(tripDate) && !itvValidUntil.isBefore(tripDate);
    }
}
