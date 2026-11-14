package uy.carga.business;

import jakarta.ejb.Local;
import java.util.List;
import uy.carga.business.dto.CompanyDetailView;
import uy.carga.business.dto.CompanyView;
import uy.carga.business.dto.PermitOverview;
import uy.carga.business.dto.PublicPermitView;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;

/**
 * Gestión de las empresas transportistas por los funcionarios (RF-07): alta y consulta de su
 * información de fiscalización, y fiscalización de los permisos de sus vehículos (RF-08). Cada
 * operación rechaza a quien no sea OFFICIAL, acá y no en el filtro (AD-05).
 */
@Local
public interface CompanyServiceLocal {

    List<CompanyView> list(Actor actor) throws AccessDeniedException;

    /** RUT de 12 dígitos y razón social obligatorios; el resto, opcional. */
    CompanyView create(Actor actor, String rut, String name, String publicName, String registrationNumber,
                       String address) throws AccessDeniedException, BusinessException;

    CompanyDetailView detail(Actor actor, Long companyId) throws AccessDeniedException, BusinessException;

    /**
     * RF-08: cuántos vehículos tienen el PNC o la ITV vencidos, sin fecha o por vencer, en total
     * y por empresa, al día de hoy. Las empresas van por nombre, de a 20 por página (page empieza
     * en 0); search filtra por nombre, Nro. de empresa, RUT o matrícula. El detalle de cada
     * vehículo está en detail.
     */
    PermitOverview permitOverview(Actor actor, String search, int page) throws AccessDeniedException;

    /**
     * Consulta pública: el permiso y la ITV de una transportista y sus vehículos, sin sesión.
     * El dato es el RUT (12 dígitos) o el Nro. de empresa.
     */
    PublicPermitView publicPermit(String query) throws BusinessException;
}
