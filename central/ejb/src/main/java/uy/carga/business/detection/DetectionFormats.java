package uy.carga.business.detection;

import java.text.NumberFormat;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Zona y formatos que comparten las reglas. Las fechas se calculan en hora de Uruguay y no con
 * la zona del servidor: una posición de las 23:30 en Montevideo ya es del día siguiente en UTC.
 */
final class DetectionFormats {

    static final ZoneId URUGUAY = ZoneId.of("America/Montevideo");

    private static final Locale ES_UY = Locale.forLanguageTag("es-UY");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(URUGUAY);

    private DetectionFormats() {
    }

    static LocalDate dayInUruguay(Instant instant) {
        return LocalDate.ofInstant(instant, URUGUAY);
    }

    static String date(LocalDate date) {
        return DATE.format(date);
    }

    static String dateTime(Instant instant) {
        return DATE_TIME.format(instant);
    }

    // 46500 -> "46.500 kg", como se escribe en Uruguay
    static String kilograms(double kilograms) {
        return NumberFormat.getIntegerInstance(ES_UY).format(Math.round(kilograms)) + " kg";
    }

    // 5 -> "5%", 2.5 -> "2,5%"
    static String percent(double percent) {
        NumberFormat format = NumberFormat.getNumberInstance(ES_UY);
        format.setMaximumFractionDigits(2);
        return format.format(percent) + "%";
    }
}
