package uy.carga.domain;

/**
 * Largos de CUC-03. Se recorta con {@link String#strip()} antes de medir y de devolver el texto.
 */
public final class TextosFiscalizacion {

    public static final int DESCARGO_MIN = 1;
    public static final int DESCARGO_MAX = 2000;
    public static final int FUNDAMENTO_MIN = 10;
    public static final int FUNDAMENTO_MAX = 2000;

    private TextosFiscalizacion() {
    }

    public static String descargo(String texto) throws FiscalizacionException {
        return validar(
                texto,
                DESCARGO_MIN,
                DESCARGO_MAX,
                "El descargo debe tener entre 1 y 2000 caracteres.");
    }

    public static String fundamento(String texto) throws FiscalizacionException {
        return validar(
                texto,
                FUNDAMENTO_MIN,
                FUNDAMENTO_MAX,
                "El fundamento debe tener entre 10 y 2000 caracteres.");
    }

    private static String validar(String texto, int min, int max, String mensaje) throws FiscalizacionException {
        String normalizado = texto == null ? "" : texto.strip();
        if (normalizado.length() < min || normalizado.length() > max) {
            throw FiscalizacionException.datoInvalido(mensaje);
        }
        return normalizado;
    }
}
