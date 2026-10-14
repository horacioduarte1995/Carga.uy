package uy.carga.persistence;

import jakarta.ejb.Local;
import java.util.List;
import uy.carga.domain.Guia;

@Local
public interface GuiaDaoLocal {

    Guia guardar(Guia guia);

    Guia actualizar(Guia guia);

    Guia find(Long id);

    List<Guia> listarPorEmpresa(Long empresaId);
}
