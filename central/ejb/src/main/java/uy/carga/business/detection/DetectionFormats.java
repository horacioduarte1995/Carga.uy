package uy.carga.business.detection;

import uy.carga.domain.Coordinates;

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

    // 46500 kg -> "46,5 t". El cálculo sigue en kilos; el texto de la infracción, en toneladas.
    static String kilograms(double kilograms) {
        NumberFormat format = NumberFormat.getNumberInstance(ES_UY);
        format.setMaximumFractionDigits(3);
        return format.format(kilograms / 1000d) + " t";
    }

    // 337412.6 -> "337 km"
    static String kilometers(double meters) {
        return NumberFormat.getIntegerInstance(ES_UY).format(Math.round(meters / 1000)) + " km";
    }

    // 500 -> "500 m"; a partir de un kilómetro, en km
    static String distance(double meters) {
        if (meters >= 1000) {
            return kilometers(meters);
        }
        return NumberFormat.getIntegerInstance(ES_UY).format(Math.round(meters)) + " m";
    }

    // Con punto y no con coma decimal, que se confundiría con la coma que separa los dos números
    static String coordinates(Coordinates coordinates) {
        return String.format(Locale.ROOT, "%.4f, %.4f", coordinates.latitude(), coordinates.longitude());
    }

    // 5 -> "5%", 2.5 -> "2,5%"
    static String percent(double percent) {
        NumberFormat format = NumberFormat.getNumberInstance(ES_UY);
        format.setMaximumFractionDigits(2);
        return format.format(percent) + "%";
    }
}
