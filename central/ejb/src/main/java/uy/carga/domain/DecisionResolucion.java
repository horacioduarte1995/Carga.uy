package uy.carga.domain;

public enum DecisionResolucion {
    CONFIRMAR,
    DESESTIMAR;

    public EstadoCasoFiscalizacion estadoDestino() {
        return this == CONFIRMAR
                ? EstadoCasoFiscalizacion.CONFIRMADA
                : EstadoCasoFiscalizacion.DESESTIMADA;
    }
}
