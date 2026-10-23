package uy.carga.domain;

public class InspectionException extends Exception {

    private static final long serialVersionUID = 1L;

    private final InspectionErrorCode code;

    public InspectionException(InspectionErrorCode code, String message) {
        super(message);
        this.code = code;
    }

    public InspectionErrorCode getCode() {
        return code;
    }

    public static InspectionException unauthenticated() {
        return new InspectionException(InspectionErrorCode.NO_AUTENTICADO, "Tenés que iniciar sesión.");
    }

    public static InspectionException unauthorized() {
        return new InspectionException(InspectionErrorCode.NO_AUTORIZADO, "No estás autorizado para esta operación.");
    }

    public static InspectionException caseNotFound() {
        return new InspectionException(InspectionErrorCode.CASO_NO_ENCONTRADO, "No existe el caso.");
    }

    public static InspectionException versionConflict() {
        return new InspectionException(
                InspectionErrorCode.CONFLICTO_VERSION, "El caso fue modificado. Volvé a cargarlo.");
    }

    public static InspectionException invalidData(String message) {
        return new InspectionException(InspectionErrorCode.DATO_INVALIDO, message);
    }

    public static InspectionException deadlineExpired() {
        return new InspectionException(
                InspectionErrorCode.PLAZO_VENCIDO, "El plazo de descargo está vencido.");
    }

    public static InspectionException isDeadlineOpen() {
        return new InspectionException(
                InspectionErrorCode.PLAZO_VIGENTE, "El plazo de descargo sigue vigente.");
    }

    public static InspectionException invalidStatus() {
        return new InspectionException(
                InspectionErrorCode.ESTADO_INVALIDO, "El caso no admite esa transición.");
    }
}
