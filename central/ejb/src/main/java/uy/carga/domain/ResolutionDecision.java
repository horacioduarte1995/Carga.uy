package uy.carga.domain;

public enum ResolutionDecision {
    CONFIRM,
    DISMISS;

    public InspectionCaseStatus targetStatus() {
        return this == CONFIRM
                ? InspectionCaseStatus.CONFIRMED
                : InspectionCaseStatus.DISMISSED;
    }
}
