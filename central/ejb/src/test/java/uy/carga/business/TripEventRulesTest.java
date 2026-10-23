package uy.carga.business;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.TripEventType;
import uy.carga.domain.WaybillStatus;

class TripEventRulesTest {

    @Test
    void startMovesAnAssignedTripToInProgress() throws BusinessException {
        assertEquals(WaybillStatus.IN_PROGRESS,
                TripEventRules.nextStatus(WaybillStatus.ASSIGNED, TripEventType.TRIP_STARTED));
    }

    @Test
    void aSecondStartIsRejected() {
        BusinessException error = assertThrows(BusinessException.class,
                () -> TripEventRules.nextStatus(WaybillStatus.IN_PROGRESS, TripEventType.TRIP_STARTED));
        assertEquals("El viaje ya tiene un inicio.", error.getMessage());
    }

    @Test
    void endWithoutStartIsRejected() {
        BusinessException error = assertThrows(BusinessException.class,
                () -> TripEventRules.nextStatus(WaybillStatus.ASSIGNED, TripEventType.TRIP_FINISHED));
        assertEquals("El viaje no admite un fin sin un inicio.", error.getMessage());
    }

    @Test
    void endFinishesATripInProgress() throws BusinessException {
        assertEquals(WaybillStatus.FINISHED,
                TripEventRules.nextStatus(WaybillStatus.IN_PROGRESS, TripEventType.TRIP_FINISHED));
    }

    @Test
    void partialLoadUnloadAndIncidentStayInProgress() throws BusinessException {
        assertEquals(WaybillStatus.IN_PROGRESS,
                TripEventRules.nextStatus(WaybillStatus.IN_PROGRESS, TripEventType.PARTIAL_LOAD));
        assertEquals(WaybillStatus.IN_PROGRESS,
                TripEventRules.nextStatus(WaybillStatus.IN_PROGRESS, TripEventType.PARTIAL_UNLOAD));
        assertEquals(WaybillStatus.IN_PROGRESS,
                TripEventRules.nextStatus(WaybillStatus.IN_PROGRESS, TripEventType.INCIDENT));
    }

    @Test
    void eventsBeforeTheTripStartsAreRejected() {
        assertThrows(BusinessException.class,
                () -> TripEventRules.nextStatus(WaybillStatus.PENDING_ASSIGNMENT, TripEventType.TRIP_STARTED));
        assertThrows(BusinessException.class,
                () -> TripEventRules.nextStatus(WaybillStatus.ASSIGNED, TripEventType.INCIDENT));
    }

    @Test
    void aFinishedTripAcceptsNothing() {
        for (TripEventType event : TripEventType.values()) {
            assertThrows(BusinessException.class, () -> TripEventRules.nextStatus(WaybillStatus.FINISHED, event));
        }
    }
}
