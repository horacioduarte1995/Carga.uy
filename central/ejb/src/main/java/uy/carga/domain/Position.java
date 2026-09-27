package uy.carga.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import lombok.*;
import org.locationtech.jts.geom.Point;

import java.time.Instant;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Entity
public class Position {
    @Id
    private String id;
    private String licensePlate;
    private Instant measuredAt;
    @Column(columnDefinition = "geography(Point,4326)")
    private Point location;
    private String tripId;
    private Instant processedAt;

}
