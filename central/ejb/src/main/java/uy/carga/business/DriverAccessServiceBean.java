package uy.carga.business;

import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import java.time.Instant;
import uy.carga.business.exception.ForbiddenException;
import uy.carga.business.exception.UnauthorizedException;
import uy.carga.domain.Driver;
import uy.carga.domain.DriverAccessToken;
import uy.carga.persistence.CatalogDaoLocal;
import uy.carga.persistence.DriverTokenDaoLocal;

@Stateless
public class DriverAccessServiceBean implements DriverAccessServiceLocal {

    @EJB
    private DriverTokenDaoLocal tokens;

    @EJB
    private CatalogDaoLocal catalog;

    @Override
    public void issue(String token, String nationalId, Instant expiresAt) {
        if (token == null || token.isBlank() || nationalId == null || nationalId.isBlank() || expiresAt == null) {
            return;
        }
        tokens.replace(nationalId, token, expiresAt);
    }

    @Override
    public Driver authenticate(String token) throws UnauthorizedException, ForbiddenException {
        if (token == null || token.isBlank()) {
            throw new UnauthorizedException("Falta el token.");
        }
        DriverAccessToken access = tokens.find(token);
        if (access == null) {
            throw new UnauthorizedException("El token no es valido.");
        }
        if (!access.getExpiresAt().isAfter(Instant.now())) {
            throw new UnauthorizedException("El token vencio.");
        }
        Driver driver = catalog.findDriverByNationalId(access.getNationalId());
        if (driver == null) {
            throw new ForbiddenException("No hay un chofer para esta cedula.");
        }
        return driver;
    }
}
