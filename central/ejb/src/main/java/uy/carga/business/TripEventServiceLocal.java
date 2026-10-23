package uy.carga.business;

import jakarta.ejb.Local;
import java.util.List;
import uy.carga.business.dto.TripEventCommand;
import uy.carga.business.exception.PhotoException;
import uy.carga.business.exception.TripSyncException;
import uy.carga.domain.Waybill;

@Local
public interface TripEventServiceLocal {

    TripEventOutcome apply(TripEventCommand command);

    /**
     * Aplica el lote ordenado por marca de tiempo dentro de cada viaje.
     * Si algún evento es de otro chofer, no aplica ninguno.
     */
    List<TripEventOutcome> sync(long driverId, List<TripEventCommand> events) throws TripSyncException;

    List<Waybill> listAssigned(long driverId);

    void savePhoto(long driverId, String eventId, byte[] jpeg) throws PhotoException;
}
