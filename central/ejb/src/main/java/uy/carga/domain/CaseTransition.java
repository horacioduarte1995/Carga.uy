package uy.carga.domain;

/**
 * Transiciones de CUC-03. {@code detectada → notificada} no está habilitada: la hace CUC-02.
 * El rol lo verifica el servicio; acá solo entran el estado y si el plazo sigue vigente.
 */
public final class CaseTransition {

    private CaseTransition() {
    }

    public static InspectionCaseStatus transition(
            InspectionCaseStatus origen,
            InspectionCaseStatus destino,
            boolean isDeadlineOpen) throws InspectionException {
        if (origen == null || destino == null) {
            throw new IllegalArgumentException("El estado es obligatorio.");
        }
        if (origen == InspectionCaseStatus.NOTIFICADA && destino == InspectionCaseStatus.EN_DESCARGO) {
            if (!isDeadlineOpen) {
                throw InspectionException.deadlineExpired();
            }
            return destino;
        }
        if (isResolution(destino)) {
            if (origen == InspectionCaseStatus.EN_DESCARGO) {
                return destino;
            }
            if (origen == InspectionCaseStatus.NOTIFICADA) {
                if (isDeadlineOpen) {
                    throw InspectionException.isDeadlineOpen();
                }
                return destino;
            }
        }
        throw InspectionException.invalidStatus();
    }

    private static boolean isResolution(InspectionCaseStatus destino) {
        return destino == InspectionCaseStatus.CONFIRMADA || destino == InspectionCaseStatus.DESESTIMADA;
    }
}
