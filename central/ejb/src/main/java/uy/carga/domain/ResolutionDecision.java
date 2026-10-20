package uy.carga.domain;

public enum ResolutionDecision {
    CONFIRMAR,
    DESESTIMAR;

    public InspectionCaseStatus targetStatus() {
        return this == CONFIRMAR
                ? InspectionCaseStatus.CONFIRMADA
                : InspectionCaseStatus.DESESTIMADA;
    }
}
