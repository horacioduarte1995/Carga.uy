package uy.carga.business;

import jakarta.ejb.Local;
import java.time.Instant;
import uy.carga.business.exception.ForbiddenException;
import uy.carga.business.exception.UnauthorizedException;
import uy.carga.domain.Driver;

@Local
public interface DriverAccessServiceLocal {

    void issue(String token, String nationalId, Instant expiresAt);

    Driver authenticate(String token) throws UnauthorizedException, ForbiddenException;
}
