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
        return new InspectionException(InspectionErrorCode.UNAUTHENTICATED, "Tenés que iniciar sesión.");
    }

    public static InspectionException unauthorized() {
        return new InspectionException(InspectionErrorCode.UNAUTHORIZED, "No estás autorizado para esta operación.");
    }

    public static InspectionException caseNotFound() {
        return new InspectionException(InspectionErrorCode.CASE_NOT_FOUND, "No existe el caso.");
    }

    public static InspectionException versionConflict() {
        return new InspectionException(
                InspectionErrorCode.VERSION_CONFLICT, "El caso fue modificado. Volvé a cargarlo.");
    }

    public static InspectionException invalidData(String message) {
        return new InspectionException(InspectionErrorCode.INVALID_DATA, message);
    }

    public static InspectionException deadlineExpired() {
        return new InspectionException(
                InspectionErrorCode.DEADLINE_EXPIRED, "El plazo de descargo está vencido.");
    }

    public static InspectionException isDeadlineOpen() {
        return new InspectionException(
                InspectionErrorCode.DEADLINE_STILL_OPEN, "El plazo de descargo sigue vigente.");
    }

    public static InspectionException invalidStatus() {
        return new InspectionException(
                InspectionErrorCode.INVALID_STATUS, "El caso no admite esa transición.");
    }
}
