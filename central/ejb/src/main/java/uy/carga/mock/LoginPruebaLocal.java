package uy.carga.mock;

import jakarta.ejb.Local;
import uy.carga.business.exception.NegocioException;

/**
 * Login de desarrollo. Se reemplaza por gub.uy (CUC-04); no implementa OIDC.
 */
@Local
public interface LoginPruebaLocal {

    UsuarioSesion ingresar(String perfil) throws NegocioException;
}
