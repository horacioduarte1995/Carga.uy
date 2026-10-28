package uy.carga.business.detection;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Regla "vehículo sin habilitación vigente" (letra, Fiscalización Automática): hay infracción
 * si un vehículo registra actividad, una posición o un pesaje, con el PNC o la ITV vencidos.
 * Un documento sin fecha cuenta como vencido, igual que en la validación de la asignación de
 * guías, y el día del vencimiento todavía es válido.
 *
 * La letra compara contra la fecha del viaje. Mientras no existan los viajes en curso, se usa
 * la fecha de la actividad.
 */
public class UnauthorizedVehicleRule implements ViolationRule {

    public static final String RULE = "UNAUTHORIZED_VEHICLE";

    @Override
    public Optional<Detection> evaluate(Fact fact, DetectionContext context) {
        LocalDate day = DetectionFormats.dayInUruguay(fact.measuredAt());
        VehicleSnapshot vehicle = context.vehicle();
        List<String> expired = new ArrayList<>();
        expiredDocument("PNC", "vencido", vehicle.pncValidUntil(), day).ifPresent(expired::add);
        expiredDocument("ITV", "vencida", vehicle.itvValidUntil(), day).ifPresent(expired::add);
        if (expired.isEmpty()) {
            return Optional.empty();
        }
        String summary = "Vehículo " + vehicle.licensePlate() + " con actividad el "
                + DetectionFormats.dateTime(fact.measuredAt()) + " (" + fact.description() + "): "
                + String.join(" y ", expired) + ".";
        return Optional.of(new Detection(RULE, DetectionKey.perVehicleAndDay(RULE, vehicle.licensePlate(), day), summary));
    }

    private static Optional<String> expiredDocument(String document, String expiredWord,
                                                    LocalDate validUntil, LocalDate day) {
        if (validUntil == null) {
            return Optional.of(document + " sin registrar");
        }
        if (validUntil.isBefore(day)) {
            return Optional.of(document + " " + expiredWord + " el " + DetectionFormats.date(validUntil));
        }
        return Optional.empty();
    }
}
