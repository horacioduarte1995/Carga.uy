package uy.carga.business;

import jakarta.ejb.Local;
import java.util.List;
import uy.carga.business.dto.PeripheralNodeView;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;
import uy.carga.integration.weighing.WeighingNodeSettings;

/**
 * ABM de nodos periféricos del administrador. La balanza habilitada de menor id es la que usa
 * el central en la consulta siguiente.
 */
@Local
public interface PeripheralNodeServiceLocal {

    List<PeripheralNodeView> list(Actor actor) throws AccessDeniedException;

    PeripheralNodeView create(Actor actor, String kind, String name, String baseUrl, String apiKey, boolean enabled)
            throws AccessDeniedException, BusinessException;

    PeripheralNodeView update(Actor actor, Long id, String name, String baseUrl, String apiKey, boolean enabled)
            throws AccessDeniedException, BusinessException;

    void delete(Actor actor, Long id) throws AccessDeniedException, BusinessException;

    /**
     * Configuración de la balanza habilitada, o null si todavía no hay nodos cargados
     * (sigue valiendo la variable de entorno).
     */
    WeighingNodeSettings weighingSettings();
}
