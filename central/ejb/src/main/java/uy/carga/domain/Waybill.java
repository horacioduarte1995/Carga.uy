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
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "waybill")
public class Waybill implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @ManyToOne(optional = false)
    @JoinColumn(name = "industry_id", nullable = false)
    private Industry industry;

    @ManyToOne(optional = false)
    @JoinColumn(name = "cargo_type_id", nullable = false)
    private CargoType cargoType;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal volume;

    @Column(name = "trip_date", nullable = false)
    private LocalDate tripDate;

    @Column(nullable = false, length = 200)
    private String origin;

    @Column(nullable = false, length = 200)
    private String destination;

    /**
     * Las localidades del catálogo de origin y destination: dan las coordenadas para el desvío de
     * ruta (CUC-02). Vacías en las Guías creadas antes del catálogo, que no se evalúan.
     */
    @ManyToOne
    @JoinColumn(name = "origin_locality_id")
    private Locality originLocality;

    @ManyToOne
    @JoinColumn(name = "destination_locality_id")
    private Locality destinationLocality;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private WaybillStatus status;

    /**
     * Sube solo cuando el frontoffice modifica la guía. No es {@code @Version}:
     * aplicar un evento del chofer no tiene que cambiarla.
     * El default permite que hbm2ddl cree la columna en una base que ya tiene Guías.
     */
    @Column(name = "front_office_version", nullable = false, columnDefinition = "integer default 0")
    private int version;

    /**
     * Quedó marcado porque llegaron eventos con una versión vieja del teléfono.
     * El default permite crear la columna sin tocar las Guías que ya existen.
     */
    @Column(name = "in_conflict", nullable = false, columnDefinition = "boolean default false")
    private boolean conflict;

    public void changedFromFrontOffice() {
        version++;
    }

    public void markConflict() {
        conflict = true;
    }

    @ManyToOne
    @JoinColumn(name = "vehicle_id")
    private Vehicle vehicle;

    @ManyToOne
    @JoinColumn(name = "driver_id")
    private Driver driver;

    @Column(name = "created_by", nullable = false, length = 100)
    private String createdBy;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}
