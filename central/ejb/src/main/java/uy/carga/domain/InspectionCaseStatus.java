package uy.carga.domain;

public enum InspectionCaseStatus {
    DETECTADA,
    NOTIFICADA,
    EN_DESCARGO,
    CONFIRMADA,
    DESESTIMADA;

    public boolean isFinal() {
        return this == CONFIRMADA || this == DESESTIMADA;
    }
}
