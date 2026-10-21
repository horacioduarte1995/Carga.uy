package uy.carga.business;

import jakarta.ejb.Local;
import uy.carga.domain.PositionEvent;

@Local
public interface InspectionServiceLocal {

    /**
     * Evalúa una posición recién guardada contra las reglas de fiscalización (CUC-02). Vuelve
     * enseguida: la evaluación sigue en otro hilo y en su propia transacción.
     */
    void positionApplied(PositionEvent event);
}
