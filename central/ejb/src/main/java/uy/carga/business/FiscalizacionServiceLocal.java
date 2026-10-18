package uy.carga.business;

import jakarta.ejb.Local;
import java.util.List;
import uy.carga.business.dto.CasoDetalle;
import uy.carga.business.dto.CasoResumen;
import uy.carga.domain.DecisionResolucion;
import uy.carga.domain.FiscalizacionException;

/**
 * Caso de uso de fiscalización. Solo local: el {@link Actor} lo arma la capa web.
 */
@Local
public interface FiscalizacionServiceLocal {

    CasoDetalle registrarDescargo(Actor actor, Long casoId, String texto) throws FiscalizacionException;

    List<CasoResumen> listarMisCasos(Actor actor) throws FiscalizacionException;

    CasoDetalle obtenerMiCaso(Actor actor, Long casoId) throws FiscalizacionException;

    List<CasoResumen> obtenerBandeja(Actor actor) throws FiscalizacionException;

    CasoDetalle obtenerCaso(Actor actor, Long casoId) throws FiscalizacionException;

    CasoDetalle resolverCaso(Actor actor, Long casoId, DecisionResolucion decision, String fundamento, Long version)
            throws FiscalizacionException;
}
