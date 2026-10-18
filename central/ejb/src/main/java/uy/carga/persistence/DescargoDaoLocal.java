package uy.carga.persistence;

import jakarta.ejb.Local;
import uy.carga.domain.Descargo;

@Local
public interface DescargoDaoLocal {

    Descargo guardar(Descargo descargo);

    Descargo findPorCaso(Long casoId);
}
