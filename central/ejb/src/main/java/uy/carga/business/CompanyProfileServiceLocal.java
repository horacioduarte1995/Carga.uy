package uy.carga.business;

import jakarta.ejb.Local;
import uy.carga.business.dto.CompanyProfileData;
import uy.carga.business.dto.CompanyProfileView;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;

/**
 * Consulta y actualización del perfil de la empresa del ciudadano responsable.
 * La empresa es siempre {@code actor.getCompanyId()} (AD-05): no entra un id del cliente.
 */
@Local
public interface CompanyProfileServiceLocal {

    CompanyProfileView get(Actor actor) throws AccessDeniedException, BusinessException;

    CompanyProfileView update(Actor actor, CompanyProfileData data) throws AccessDeniedException, BusinessException;
}
