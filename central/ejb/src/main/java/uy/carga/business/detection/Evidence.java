package uy.carga.business.detection;

import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Prueba de que un vehículo tuvo actividad sin habilitación vigente. Es lo que CUC-03 le
 * muestra al funcionario y a la empresa junto con el descargo: la actividad registrada y qué
 * documento estaba vencido, o sin registrar, ese día.
 */
public record Evidence(String eventId,
                       String licensePlate,
                       Instant measuredAt,
                       LocalDate activityDate,
                       List<ExpiredDocument> expiredDocuments) {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    public enum Document {
        PNC("PNC", "vencido"),
        ITV("ITV", "vencida");

        private final String label;
        private final String expired;

        Document(String label, String expired) {
            this.label = label;
            this.expired = expired;
        }
    }

    // validUntil es null cuando el vehículo no tiene ese documento registrado
    public record ExpiredDocument(Document document, LocalDate validUntil) {
    }

    public Evidence {
        expiredDocuments = List.copyOf(expiredDocuments);
    }

    // En español porque lo lee el usuario en pantalla
    public String summary() {
        String documents = expiredDocuments.stream()
                .map(d -> d.validUntil() == null
                        ? d.document().label + " sin registrar"
                        : d.document().label + " " + d.document().expired + " el " + DATE.format(d.validUntil()))
                .collect(Collectors.joining(" y "));
        return "Vehículo " + licensePlate + " con actividad el " + DATE.format(activityDate)
                + " (posición " + eventId + "): " + documents + ".";
    }
}
