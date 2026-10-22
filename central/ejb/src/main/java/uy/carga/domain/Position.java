package uy.carga.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.*;
import org.locationtech.jts.geom.Point;

import java.time.Instant;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Entity
// La ruta de un viaje busca por Guía y ordena por measuredAt (R6): sin el índice, cada consulta
// recorre las posiciones de todos los viajes
@Table(indexes = @Index(name = "position_waybill_measured", columnList = "waybill_id, measuredAt"))
public class Position {
    @Id
    private String id;
    private String licensePlate;
    private Instant measuredAt;
    @Column(columnDefinition = "geography(Point,4326)")
    private Point location;
    // Sin @ManyToOne: guardar una posición no tiene que cargar su Guía, y una posición sin Guía
    // es un dato válido (R4.2, "viaje sin Guía")
    @Column(name = "waybill_id")
    private Long waybillId;

}
