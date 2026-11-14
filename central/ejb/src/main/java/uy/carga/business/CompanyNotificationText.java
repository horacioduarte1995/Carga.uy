package uy.carga.business;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import uy.carga.domain.DefenseDeadline;
import uy.carga.domain.InspectionCaseStatus;
import uy.carga.domain.ViolationType;

/**
 * Texto que queda guardado en la bandeja. El plazo usa la misma cuenta que {@link DefenseDeadline}:
 * el día de la notificación y el día límite son inclusive.
 */
public final class CompanyNotificationText {

    private static final ZoneId URUGUAY = ZoneId.of("America/Montevideo");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter MOMENT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(URUGUAY);
    private static final int EVIDENCE_MAX = 240;

    private CompanyNotificationText() {
    }

    public static LocalDate lastOpenDay(LocalDate notificationDate, int days) {
        LocalDate last = notificationDate.plusDays(days);
        if (!DefenseDeadline.isOpen(notificationDate, days, last)
                || DefenseDeadline.isOpen(notificationDate, days, last.plusDays(1))) {
            throw new IllegalArgumentException("El plazo de descargo no cierra en el día esperado.");
        }
        return last;
    }

    public static String generated(ViolationType type, String evidence, Instant detectedAt, LocalDate today, int days) {
        LocalDate limit = lastOpenDay(today, days);
        String when = detectedAt == null ? "sin fecha de detección" : MOMENT.format(detectedAt);
        return "Se generó un caso por " + label(type) + ". Evidencia: " + summary(evidence)
                + ". Fecha: " + when + ". Plazo de descargo: " + days
                + " días corridos desde el " + DAY.format(today) + ", inclusive hasta el " + DAY.format(limit) + ".";
    }

    public static String defense(ViolationType type, String text) {
        return "Se presentó el descargo del caso por " + label(type) + ". Descargo: " + summary(text);
    }

    public static String resolved(InspectionCaseStatus status, String grounds) {
        if (status != InspectionCaseStatus.CONFIRMADA && status != InspectionCaseStatus.DESESTIMADA) {
            throw new IllegalArgumentException("Una resolución inválida no genera notificación.");
        }
        String decision = status == InspectionCaseStatus.CONFIRMADA ? "confirmada" : "desestimada";
        return "La infracción fue " + decision + ". Fundamento: " + grounds;
    }

    private static String summary(String evidence) {
        if (evidence == null || evidence.isBlank()) {
            return "sin evidencia resumida";
        }
        String text = evidence.strip();
        if (text.length() <= EVIDENCE_MAX) {
            return text;
        }
        return text.substring(0, EVIDENCE_MAX) + "…";
    }

    private static String label(ViolationType type) {
        return switch (type) {
            case EXCESO_CARGA -> "exceso de carga";
            case VEHICULO_SIN_HABILITACION -> "vehículo sin habilitación";
            case VIAJE_SIN_GUIA -> "viaje sin guía";
            case DESVIO_DE_RUTA -> "desvío de ruta";
        };
    }
}
