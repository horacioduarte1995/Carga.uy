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
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import jakarta.json.bind.annotation.JsonbTransient;
import lombok.Getter;
import lombok.Setter;
import org.locationtech.jts.geom.LineString;

@Getter
@Setter
@Entity
@Table(name = "waybill", indexes = {
        @Index(name = "waybill_status_trip_date", columnList = "status, trip_date"),
        @Index(name = "waybill_vehicle", columnList = "vehicle_id")
})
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

    /** Calle y número, o un lugar concreto. Nominatim geocodifica esto dentro de la localidad. */
    @Column(name = "origin_address", length = 200)
    private String originAddress;

    @Column(name = "destination_address", length = 200)
    private String destinationAddress;

    /**
     * Las localidades del catálogo de origin y destination. Las coordenadas que usa la ruta son
     * las de Nominatim, guardadas abajo; las del catálogo son el respaldo si Nominatim no encuentra
     * el lugar.
     */
    @ManyToOne
    @JoinColumn(name = "origin_locality_id")
    private Locality originLocality;

    @ManyToOne
    @JoinColumn(name = "destination_locality_id")
    private Locality destinationLocality;

    /** Coordenadas geocodificadas. Vacías si Nominatim no respondió: se completan después. */
    @Column(name = "origin_latitude")
    private Double originLatitude;

    @Column(name = "origin_longitude")
    private Double originLongitude;

    @Column(name = "destination_latitude")
    private Double destinationLatitude;

    @Column(name = "destination_longitude")
    private Double destinationLongitude;

    /**
     * Ruta prevista por carretera, calculada al asignar el vehículo. La regla de desvío mide contra
     * esta línea. No se serializa: es una geometría, no un dato de la pantalla.
     */
    @JsonbTransient
    @Column(name = "planned_route", columnDefinition = "geography(LineString,4326)")
    private LineString plannedRoute;

    /** Aviso cuando Nominatim o GraphHopper fallan. La Guía se guarda igual. */
    @Column(name = "route_notice", length = 300)
    private String routeNotice;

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

    /**
     * El viaje terminó y Balanzas no respondió. La regla de exceso queda para cuando vuelva.
     * El default crea la columna en una base que ya tiene Guías.
     */
    @Column(name = "weighing_pending", nullable = false, columnDefinition = "boolean default false")
    private boolean weighingPending;

    /**
     * La última consulta de pesajes de un viaje en curso no pudo hacerse. Los pesajes ya
     * guardados siguen valiendo; la pantalla avisa que pueden estar atrasados.
     */
    @Column(name = "weighing_stale", nullable = false, columnDefinition = "boolean default false")
    private boolean weighingStale;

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
