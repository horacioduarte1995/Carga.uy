package uy.carga.persistence;

import jakarta.ejb.Local;
import java.util.List;
import uy.carga.domain.HistorialTransicion;

/**
 * Solo alta y lectura. La transición registrada no se actualiza ni se borra.
 */
@Local
public interface HistorialTransicionDaoLocal {

    HistorialTransicion guardar(HistorialTransicion transicion);

    List<HistorialTransicion> listarPorCaso(Long casoId);
}
