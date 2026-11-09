package uy.carga.persistence;

import jakarta.ejb.Local;
import java.util.List;
import uy.carga.domain.Waybill;

@Local
public interface WaybillDaoLocal {

    Waybill save(Waybill waybill);

    Waybill update(Waybill waybill);

    Waybill find(Long id);

    List<Waybill> listByCompany(Long companyId);

    List<Waybill> listAssignedToDriver(Long driverId);

    /** Guías a las que todavía les falta geocodificar el origen o el destino. */
    List<Waybill> pendingGeocodes();

    /** Guías con vehículo y coordenadas, todavía sin la ruta prevista. */
    List<Waybill> pendingRoutes();

    /** Viajes terminados cuyo pesaje no se pudo pedir porque Balanzas no respondió. */
    default List<Waybill> pendingWeighings() {
        throw new UnsupportedOperationException();
    }
}
