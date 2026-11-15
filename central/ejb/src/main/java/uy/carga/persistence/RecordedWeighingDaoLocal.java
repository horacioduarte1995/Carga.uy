package uy.carga.persistence;

import jakarta.ejb.Local;
import java.time.Instant;
import java.util.List;
import uy.carga.domain.RecordedWeighing;

@Local
public interface RecordedWeighingDaoLocal {

    /** Guarda el pesaje. Si el id ya estaba, actualiza esa fila. */
    void save(RecordedWeighing weighing);

    /**
     * {@code platePattern} es un LIKE ya armado, o null. {@code toExclusive} no se incluye.
     * {@code waybillId} null no filtra por guía.
     */
    List<RecordedWeighing> search(String platePattern, Instant fromInclusive, Instant toExclusive, Long waybillId,
                                  int offset, int limit);

    long count(String platePattern, Instant fromInclusive, Instant toExclusive, Long waybillId);
}
