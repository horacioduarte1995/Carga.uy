package uy.carga.persistence;

import jakarta.ejb.Local;
import java.util.List;
import uy.carga.domain.TransitionHistory;

/**
 * Solo alta y lectura. La transición registrada no se actualiza ni se borra.
 */
@Local
public interface TransitionHistoryDaoLocal {

    TransitionHistory save(TransitionHistory transicion);

    List<TransitionHistory> listByCase(Long caseId);
}
