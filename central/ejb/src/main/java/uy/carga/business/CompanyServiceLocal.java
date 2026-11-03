package uy.carga.business;

import jakarta.ejb.Local;
import java.util.List;
import uy.carga.business.dto.CompanyDetailView;
import uy.carga.business.dto.CompanyView;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;

/**
 * Gestión de las empresas transportistas por los funcionarios (RF-07): alta y consulta de su
 * información de fiscalización. Cada operación rechaza a quien no sea OFFICIAL, acá y no en el
 * filtro (AD-05).
 */
@Local
public interface CompanyServiceLocal {

    List<CompanyView> list(Actor actor) throws AccessDeniedException;

    /** RUT de 12 dígitos y razón social obligatorios; el resto, opcional. */
    CompanyView create(Actor actor, String rut, String name, String publicName, String registrationNumber,
                       String address) throws AccessDeniedException, BusinessException;

    CompanyDetailView detail(Actor actor, Long companyId) throws AccessDeniedException, BusinessException;
}
