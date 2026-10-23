package uy.carga.persistence;

import jakarta.ejb.Local;
import java.time.Instant;
import uy.carga.domain.DriverAccessToken;

@Local
public interface DriverTokenDaoLocal {

    void replace(String nationalId, String token, Instant expiresAt);

    DriverAccessToken find(String token);
}
