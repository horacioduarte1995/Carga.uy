package uy.carga.persistence;

import jakarta.ejb.Local;
import java.util.List;
import uy.carga.domain.PeripheralNode;
import uy.carga.domain.PeripheralNodeKind;

@Local
public interface PeripheralNodeDaoLocal {

    List<PeripheralNode> list();

    PeripheralNode find(Long id);

    PeripheralNode save(PeripheralNode node);

    void delete(PeripheralNode node);

    long count();

    /** El primero habilitado de ese tipo, por id. */
    PeripheralNode firstEnabled(PeripheralNodeKind kind);
}
