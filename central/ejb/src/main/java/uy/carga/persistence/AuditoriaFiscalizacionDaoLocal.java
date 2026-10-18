package uy.carga.persistence;

import jakarta.ejb.Local;
import java.util.List;
import uy.carga.domain.AuditoriaFiscalizacion;

/**
 * Solo alta y lectura. No hay actualizar ni eliminar: la pista es de solo agregado.
 */
@Local
public interface AuditoriaFiscalizacionDaoLocal {

    AuditoriaFiscalizacion guardar(AuditoriaFiscalizacion auditoria);

    List<AuditoriaFiscalizacion> listarPorCaso(Long casoId);
}
