package uy.carga.domain;

/**
 * Largos de CUC-03. Se recorta con {@link String#strip()} antes de medir y de devolver el texto.
 */
public final class InspectionTexts {

    public static final int DEFENSE_MIN = 1;
    public static final int DEFENSE_MAX = 2000;
    public static final int GROUNDS_MIN = 10;
    public static final int GROUNDS_MAX = 2000;

    private InspectionTexts() {
    }

    public static String defense(String text) throws InspectionException {
        return validar(
                text,
                DEFENSE_MIN,
                DEFENSE_MAX,
                "El descargo debe tener entre 1 y 2000 caracteres.");
    }

    public static String grounds(String text) throws InspectionException {
        return validar(
                text,
                GROUNDS_MIN,
                GROUNDS_MAX,
                "El fundamento debe tener entre 10 y 2000 caracteres.");
    }

    private static String validar(String text, int min, int max, String message) throws InspectionException {
        String normalizado = text == null ? "" : text.strip();
        if (normalizado.length() < min || normalizado.length() > max) {
            throw InspectionException.invalidData(message);
        }
        return normalizado;
    }
}
