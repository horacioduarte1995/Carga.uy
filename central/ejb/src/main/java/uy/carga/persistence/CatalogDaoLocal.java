package uy.carga.persistence;

import jakarta.ejb.Local;
import java.util.List;
import uy.carga.domain.Driver;
import uy.carga.domain.Company;
import uy.carga.domain.Industry;
import uy.carga.domain.CargoType;
import uy.carga.domain.Vehicle;

@Local
public interface CatalogDaoLocal {

    Company findCompany(Long id);

    Industry findIndustry(Long id);

    CargoType findCargoType(Long id);

    Vehicle findVehicle(Long id);

    Driver findDriver(Long id);

    Driver findDriverByNationalId(String nationalId);

    List<Industry> listIndustries();

    List<CargoType> listCargoTypes();

    List<Vehicle> listVehiclesByCompany(Long companyId);

    Vehicle findByLicensePlate(String licensePlate);

    Vehicle save(Vehicle vehicle);

    void delete(Vehicle vehicle);

    boolean isInUse(Long vehicleId);

    List<Driver> listDriversByCompany(Long companyId);

    List<Company> listCompanies();
}
