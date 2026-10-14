package uy.carga.persistence;

import jakarta.ejb.Local;
import java.util.List;
import uy.carga.domain.Chofer;
import uy.carga.domain.Empresa;
import uy.carga.domain.Rubro;
import uy.carga.domain.TipoCarga;
import uy.carga.domain.Vehiculo;

@Local
public interface CatalogoDaoLocal {

    Empresa findEmpresa(Long id);

    Rubro findRubro(Long id);

    TipoCarga findTipoCarga(Long id);

    Vehiculo findVehiculo(Long id);

    Chofer findChofer(Long id);

    List<Rubro> listarRubros();

    List<TipoCarga> listarTiposCarga();

    List<Vehiculo> listarVehiculosPorEmpresa(Long empresaId);

    List<Chofer> listarChoferesPorEmpresa(Long empresaId);

    List<Empresa> listarEmpresas();
}
