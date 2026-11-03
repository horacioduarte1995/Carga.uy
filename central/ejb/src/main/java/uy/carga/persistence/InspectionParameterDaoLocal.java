package uy.carga.persistence;

import jakarta.ejb.Local;
import uy.carga.domain.InspectionParameter;

@Local
public interface InspectionParameterDaoLocal {

    /**
     * Días corridos del plazo de descargo, leídos de la base en cada llamada.
     * {@code null} si todavía no hay fila de parámetros.
     */
    Integer defenseDeadlineDays();

    /** La fila de parámetros, o {@code null} si todavía no hay. */
    InspectionParameter find();

    InspectionParameter save(InspectionParameter parameter);
}
