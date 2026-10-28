package uy.carga.business.detection;

import java.time.LocalDate;
import java.util.Optional;

/**
 * Regla "viaje sin guía" (letra, Fiscalización Automática): hay infracción si llega una
 * posición o un pesaje de un vehículo que no tiene un viaje asignado y en curso. Si lo tenía o
 * no, lo decide quien llama al motor (DetectionContext.hasActiveWaybill).
 *
 * Un caso por vehículo y por día, igual que la regla de habilitación.
 */
public class NoWaybillRule implements ViolationRule {

    public static final String RULE = "NO_WAYBILL";

    @Override
    public Optional<Detection> evaluate(Fact fact, DetectionContext context) {
        if (context.hasActiveWaybill()) {
            return Optional.empty();
        }
        LocalDate day = DetectionFormats.dayInUruguay(fact.measuredAt());
        String summary = "Vehículo " + context.vehicle().licensePlate() + " con actividad el "
                + DetectionFormats.dateTime(fact.measuredAt()) + " (" + fact.description()
                + ") sin un viaje asignado y en curso.";
        return Optional.of(new Detection(RULE, DetectionKey.perVehicleAndDay(RULE, context.vehicle().licensePlate(), day), summary));
    }
}
