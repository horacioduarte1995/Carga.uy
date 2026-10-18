package uy.carga.domain;

public enum EstadoCasoFiscalizacion {
    DETECTADA,
    NOTIFICADA,
    EN_DESCARGO,
    CONFIRMADA,
    DESESTIMADA;

    public boolean esFinal() {
        return this == CONFIRMADA || this == DESESTIMADA;
    }
}
