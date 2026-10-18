package uy.carga.domain;

public class FiscalizacionException extends Exception {

    private static final long serialVersionUID = 1L;

    private final CodigoFiscalizacion codigo;

    public FiscalizacionException(CodigoFiscalizacion codigo, String message) {
        super(message);
        this.codigo = codigo;
    }

    public CodigoFiscalizacion getCodigo() {
        return codigo;
    }

    public static FiscalizacionException noAutenticado() {
        return new FiscalizacionException(CodigoFiscalizacion.NO_AUTENTICADO, "Tenés que iniciar sesión.");
    }

    public static FiscalizacionException noAutorizado() {
        return new FiscalizacionException(CodigoFiscalizacion.NO_AUTORIZADO, "No estás autorizado para esta operación.");
    }

    public static FiscalizacionException casoNoEncontrado() {
        return new FiscalizacionException(CodigoFiscalizacion.CASO_NO_ENCONTRADO, "No existe el caso.");
    }

    public static FiscalizacionException conflictoVersion() {
        return new FiscalizacionException(
                CodigoFiscalizacion.CONFLICTO_VERSION, "El caso fue modificado. Volvé a cargarlo.");
    }

    public static FiscalizacionException datoInvalido(String message) {
        return new FiscalizacionException(CodigoFiscalizacion.DATO_INVALIDO, message);
    }

    public static FiscalizacionException plazoVencido() {
        return new FiscalizacionException(
                CodigoFiscalizacion.PLAZO_VENCIDO, "El plazo de descargo está vencido.");
    }

    public static FiscalizacionException plazoVigente() {
        return new FiscalizacionException(
                CodigoFiscalizacion.PLAZO_VIGENTE, "El plazo de descargo sigue vigente.");
    }

    public static FiscalizacionException estadoInvalido() {
        return new FiscalizacionException(
                CodigoFiscalizacion.ESTADO_INVALIDO, "El caso no admite esa transición.");
    }
}
