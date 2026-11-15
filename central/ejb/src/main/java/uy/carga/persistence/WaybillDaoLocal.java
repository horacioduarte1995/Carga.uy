package uy.carga.persistence;

import jakarta.ejb.Local;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import uy.carga.domain.Waybill;
import uy.carga.domain.WaybillStatus;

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

    /** Viajes en curso o realizados, con los filtros que manda el funcionario. La matrícula ya viene como patrón. */
    default List<TripRow> searchTrips(WaybillStatus status, LocalDate from, LocalDate to, Long companyId,
                                      String platePattern, int offset, int limit) {
        throw new UnsupportedOperationException();
    }

    default long countTrips(WaybillStatus status, LocalDate from, LocalDate to, Long companyId, String platePattern) {
        throw new UnsupportedOperationException();
    }

    default TripRow findTrip(Long id) {
        return null;
    }

    default List<TripRow> findTrips(Collection<Long> ids) {
        return List.of();
    }

    /** Viajes en curso con vehículo, para pedirles los pesajes. Como máximo {@code limit}. */
    default List<Waybill> inProgressForWeighing(int limit) {
        return List.of();
    }
}
