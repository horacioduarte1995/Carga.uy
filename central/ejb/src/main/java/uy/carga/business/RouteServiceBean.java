package uy.carga.business;

import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import jakarta.inject.Inject;
import java.util.Optional;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.domain.UserRole;
import uy.carga.mock.SessionUser;
import uy.carga.persistence.PositionRepository;
import uy.carga.persistence.WaybillDaoLocal;

/**
 * La ruta de un viaje, para el monitoreo del funcionario (R6; letra, Funcionalidades
 * Funcionarios - Frontoffice, punto 4).
 *
 * El rol se controla acá y no solo en el recurso REST (letra, Seguridad 3). El login de gub.uy
 * guarda el usuario en la sesión HTTP sin pasar por la seguridad del contenedor, así que
 * @RolesAllowed no lo vería: el usuario llega como parámetro.
 */
@Stateless
public class RouteServiceBean implements RouteServiceLocal {

    @Inject
    private PositionRepository positions;

    @EJB
    private WaybillDaoLocal waybills;

    @Override
    public Optional<String> routeOf(Long waybillId, SessionUser user) throws AccessDeniedException {
        if (user == null || !UserRole.OFFICIAL.name().equals(user.getRole())) {
            throw new AccessDeniedException("The route of a trip is only for officials");
        }
        // Una Guía que no existe no es lo mismo que una sin posiciones, que tiene la ruta vacía
        if (waybills.find(waybillId) == null) {
            return Optional.empty();
        }
        return Optional.of(positions.routeGeoJson(waybillId));
    }
}
