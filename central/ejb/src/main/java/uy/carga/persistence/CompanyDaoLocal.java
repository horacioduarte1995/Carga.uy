package uy.carga.persistence;

import jakarta.ejb.Local;
import java.time.LocalDate;
import java.util.List;
import uy.carga.business.dto.PermitOverview;
import uy.carga.domain.CitizenProfile;
import uy.carga.domain.Company;
import uy.carga.domain.Driver;
import uy.carga.domain.InspectionCase;
import uy.carga.domain.UserAssignment;
import uy.carga.domain.Vehicle;

/**
 * Las empresas transportistas, lo que el funcionario consulta de cada una (RF-07) y el
 * panorama de los permisos de sus vehículos (RF-08).
 */
@Local
public interface CompanyDaoLocal {

    List<Company> list();

    Company find(Long id);

    /** La empresa con ese RUT, o null. */
    Company findByRut(String rut);

    /** La empresa con ese Nro. de empresa, o null. La comparación no distingue mayúsculas. */
    Company findByRegistrationNumber(String registrationNumber);

    Company save(Company company);

    List<CitizenProfile> listCitizens(Long companyId);

    /** Cédulas asociadas a la empresa que todavía no entraron con gub.uy. */
    List<UserAssignment> listPendingUsers(Long companyId);

    List<Driver> listDrivers(Long companyId);

    List<Vehicle> listVehicles(Long companyId);

    /**
     * RF-08: una página de empresas, por nombre, con cuántos vehículos tienen el PNC o la ITV
     * vencidos o sin fecha y cuántos por vencer (vencen hasta expiringUntil). search, en null,
     * trae todas; si no, las que lo contienen en el nombre, el Nro. de empresa, el RUT o la
     * matrícula de un vehículo.
     */
    List<PermitOverview.CompanyRow> permitCounts(String search, LocalDate today, LocalDate expiringUntil,
                                                 int first, int max);

    /** Cuántas empresas coinciden con search (null: todas). */
    long countCompanies(String search);

    /** Los mismos conteos que permitCounts, sobre todos los vehículos. */
    PermitOverview.Counts permitTotals(LocalDate today, LocalDate expiringUntil);

    List<InspectionCase> listCases(Long companyId);
}
