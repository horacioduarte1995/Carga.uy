package uy.carga.domain;

public enum InspectionCaseStatus {
    DETECTED,
    NOTIFIED,
    IN_DEFENSE,
    CONFIRMED,
    DISMISSED;

    public boolean isFinal() {
        return this == CONFIRMED || this == DISMISSED;
    }
}
