package uy.carga.business;

import jakarta.ejb.Local;
import uy.carga.business.dto.InspectionParametersView;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;

/**
 * Parámetros de fiscalización del backoffice (RF-14): plazo de descargo y tolerancias de la
 * fiscalización automática. Cada operación rechaza a quien no sea ADMIN, acá y no en el filtro.
 */
@Local
public interface InspectionParameterServiceLocal {

    /** Los vigentes; los de por defecto si todavía no hay fila. */
    InspectionParametersView get(Actor actor) throws AccessDeniedException;

    /** Los tres valores son obligatorios. El motor los usa desde el hecho siguiente. */
    InspectionParametersView update(Actor actor, Integer defenseDeadlineDays, Double excessWeightTolerancePercent,
                                    Double routeDeviationToleranceMeters)
            throws AccessDeniedException, BusinessException;
}
