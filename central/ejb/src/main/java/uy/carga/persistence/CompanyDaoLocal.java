package uy.carga.persistence;

import jakarta.ejb.Local;
import java.util.List;
import uy.carga.domain.CitizenProfile;
import uy.carga.domain.Company;
import uy.carga.domain.Driver;
import uy.carga.domain.InspectionCase;
import uy.carga.domain.UserAssignment;
import uy.carga.domain.Vehicle;

/**
 * Las empresas transportistas y lo que el funcionario consulta de cada una (RF-07).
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

    /** Los vehículos de todas las empresas, con su empresa ya cargada (RF-08). */
    List<Vehicle> listAllVehicles();

    List<InspectionCase> listCases(Long companyId);
}
