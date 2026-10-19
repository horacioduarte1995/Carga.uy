package uy.carga.business.detection;

import uy.carga.business.detection.Evidence.Document;
import uy.carga.business.detection.Evidence.ExpiredDocument;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Regla "vehículo sin habilitación vigente" (letra, Fiscalización Automática): hay infracción
 * si un vehículo registra actividad con el PNC o la ITV vencidos. Un documento sin fecha
 * cuenta como vencido, igual que en la validación de la asignación de guías.
 *
 * El día del vencimiento todavía es válido. La fecha de la actividad se calcula en hora de
 * Uruguay y no con la zona del servidor: una posición de las 23:30 en Montevideo ya es del día
 * siguiente en UTC.
 *
 * La letra compara contra la fecha del viaje. Mientras no existan los viajes en curso, se usa
 * la fecha de la actividad.
 */
public class UnauthorizedVehicleRule {

    public static final String RULE = "UNAUTHORIZED_VEHICLE";

    static final ZoneId URUGUAY = ZoneId.of("America/Montevideo");

    public Optional<Evidence> evaluate(String eventId, String licensePlate, Instant measuredAt,
                                       LocalDate pncValidUntil, LocalDate itvValidUntil) {
        LocalDate activityDate = LocalDate.ofInstant(measuredAt, URUGUAY);
        List<ExpiredDocument> expired = new ArrayList<>();
        if (isExpired(pncValidUntil, activityDate)) {
            expired.add(new ExpiredDocument(Document.PNC, pncValidUntil));
        }
        if (isExpired(itvValidUntil, activityDate)) {
            expired.add(new ExpiredDocument(Document.ITV, itvValidUntil));
        }
        if (expired.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new Evidence(eventId, licensePlate, measuredAt, activityDate, expired));
    }

    // Un caso por vehículo y por día: el camión reporta cada minuto, y abrir un caso por
    // posición llenaría la bandeja del funcionario con el mismo problema
    public DetectionKey detectionKey(Evidence evidence) {
        return new DetectionKey(RULE, evidence.licensePlate(), evidence.activityDate());
    }

    private static boolean isExpired(LocalDate validUntil, LocalDate activityDate) {
        return validUntil == null || validUntil.isBefore(activityDate);
    }
}
