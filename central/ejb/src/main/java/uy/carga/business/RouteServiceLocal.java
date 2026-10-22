package uy.carga.business;

import jakarta.ejb.Local;
import java.util.Optional;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.mock.SessionUser;

@Local
public interface RouteServiceLocal {

    /** La ruta en GeoJSON, o vacío si la Guía no existe. */
    Optional<String> routeOf(Long waybillId, SessionUser user) throws AccessDeniedException;
}
