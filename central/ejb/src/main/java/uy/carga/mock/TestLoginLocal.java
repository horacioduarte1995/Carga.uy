package uy.carga.mock;

import jakarta.ejb.Local;
import uy.carga.business.exception.BusinessException;

/**
 * Login de desarrollo. Se reemplaza por gub.uy (CUC-04); no implementa OIDC.
 */
@Local
public interface TestLoginLocal {

    SessionUser signIn(String perfil) throws BusinessException;
}
