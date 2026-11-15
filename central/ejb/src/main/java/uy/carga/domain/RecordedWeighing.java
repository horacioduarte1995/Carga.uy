package uy.carga.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;

/**
 * Pesaje que el central ya le pidió al nodo de balanzas y guardó para poder listarlo.
 * El nodo solo responde por matrícula y fecha, así que la pantalla no lo consulta:
 * lee esta tabla. El id es el del nodo: volver a pedir el mismo pesaje actualiza la fila
 * y no abre otra.
 */
@Getter
@Setter
@Entity
@Table(name = "recorded_weighing", indexes = {
        @Index(name = "recorded_weighing_plate_measured", columnList = "license_plate, measured_at"),
        @Index(name = "recorded_weighing_waybill", columnList = "waybill_id")
})
public class RecordedWeighing implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @Column(length = 80)
    private String id;

    @Column(name = "license_plate", nullable = false, length = 20)
    private String licensePlate;

    @Column(name = "toll_station", nullable = false, length = 200)
    private String tollStation;

    @Column(name = "measured_at", nullable = false)
    private Instant measuredAt;

    @Column(name = "gross_weight_kg", nullable = false)
    private double grossWeightKg;

    @Column(name = "waybill_id")
    private Long waybillId;
}
