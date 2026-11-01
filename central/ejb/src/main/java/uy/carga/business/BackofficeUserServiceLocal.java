package uy.carga.business;

import jakarta.ejb.Local;
import java.util.List;
import uy.carga.business.dto.BackofficeUserView;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.UserRole;

/**
 * Alta, modificación, baja lógica y consulta de usuarios del backoffice.
 * Cada operación recibe al Actor y rechaza a quien no sea ADMIN, acá y no en el filtro.
 */
@Local
public interface BackofficeUserServiceLocal {

    BackofficeUserView crear(Actor actor, String username, String fullName, String password, UserRole role)
            throws AccessDeniedException, BusinessException;

    /** Cambia datos del usuario, como el nombre. No cambia la contraseña ni el rol. */
    BackofficeUserView modificar(Actor actor, Long id, String fullName)
            throws AccessDeniedException, BusinessException;

    BackofficeUserView cambiarRol(Actor actor, Long id, UserRole role)
            throws AccessDeniedException, BusinessException;

    /** Baja lógica si activo es false. No borra la fila. */
    BackofficeUserView activar(Actor actor, Long id, boolean activo)
            throws AccessDeniedException, BusinessException;

    void restablecerContrasena(Actor actor, Long id, String password)
            throws AccessDeniedException, BusinessException;

    BackofficeUserView consultar(Actor actor, Long id) throws AccessDeniedException, BusinessException;

    List<BackofficeUserView> listar(Actor actor) throws AccessDeniedException;
}
