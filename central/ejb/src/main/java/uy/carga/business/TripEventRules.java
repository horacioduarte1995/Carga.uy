package uy.carga.business;

import uy.carga.business.exception.BusinessException;
import uy.carga.domain.TripEventType;
import uy.carga.domain.WaybillStatus;


public final class TripEventRules {

    private TripEventRules() {
    }

    public static WaybillStatus nextStatus(WaybillStatus current, TripEventType event) throws BusinessException {
        if (current == null || event == null) {
            throw new BusinessException("Faltan el estado del viaje o el tipo de evento.");
        }
        return switch (event) {
            case TRIP_STARTED -> start(current);
            case TRIP_FINISHED -> end(current);
            case PARTIAL_LOAD, PARTIAL_UNLOAD, INCIDENT -> duringTrip(current);
        };
    }

    private static WaybillStatus start(WaybillStatus current) throws BusinessException {
        if (current == WaybillStatus.ASSIGNED) {
            return WaybillStatus.IN_PROGRESS;
        }
        if (current == WaybillStatus.IN_PROGRESS) {
            throw new BusinessException("El viaje ya tiene un inicio.");
        }
        throw new BusinessException("El viaje no admite un inicio en este estado.");
    }

    private static WaybillStatus end(WaybillStatus current) throws BusinessException {
        if (current == WaybillStatus.IN_PROGRESS) {
            return WaybillStatus.FINISHED;
        }
        throw new BusinessException("El viaje no admite un fin sin un inicio.");
    }

    private static WaybillStatus duringTrip(WaybillStatus current) throws BusinessException {
        if (current == WaybillStatus.IN_PROGRESS) {
            return current;
        }
        throw new BusinessException("Ese evento solo se admite con el viaje en curso.");
    }
}
