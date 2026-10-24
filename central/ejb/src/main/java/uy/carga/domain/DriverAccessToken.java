package uy.carga.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;

/** Token que el central le da al chofer después del login con gub.uy, para la API móvil. */
@Getter
@Setter
@Entity
@Table(name = "driver_access_token")
public class DriverAccessToken {

    @Id
    @Column(length = 80)
    private String token;

    @Column(name = "national_id", nullable = false, length = 20)
    private String nationalId;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;
}
