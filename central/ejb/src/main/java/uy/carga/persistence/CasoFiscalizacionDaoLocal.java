package uy.carga.persistence;

import jakarta.ejb.Local;
import java.util.List;
import uy.carga.domain.CasoFiscalizacion;
import uy.carga.domain.EstadoCasoFiscalizacion;

@Local
public interface CasoFiscalizacionDaoLocal {

    CasoFiscalizacion find(Long id);

    List<CasoFiscalizacion> listarPorEmpresa(Long empresaId);

    List<CasoFiscalizacion> listarPorEstados(List<EstadoCasoFiscalizacion> estados);
}
