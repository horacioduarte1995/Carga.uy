package uy.carga.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.io.Serializable;
import lombok.Getter;
import lombok.Setter;

/**
 * Coordenadas ya pedidas a Nominatim. El servidor público permite una consulta por segundo, así
 * que la misma localidad no se vuelve a pedir.
 */
@Getter
@Setter
@Entity
@Table(name = "geocode_cache")
public class GeocodedPlace implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @Column(length = 220)
    private String query;

    @Column(nullable = false)
    private double latitude;

    @Column(nullable = false)
    private double longitude;
}
