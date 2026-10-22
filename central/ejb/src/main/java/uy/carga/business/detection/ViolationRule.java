package uy.carga.business.detection;

import java.util.Optional;

/**
 * Una regla de la fiscalización automática. Es el punto de extensión del motor (SAD, CUC-02):
 * una regla nueva implementa esta interfaz y se agrega en DetectionEngine.
 */
public interface ViolationRule {

    // Vacío si el hecho no incumple la regla, o si la regla no aplica a ese tipo de hecho
    Optional<Detection> evaluate(Fact fact, DetectionContext context);
}
