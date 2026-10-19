package uy.carga.business.detection;

import java.util.List;
import java.util.Optional;

/**
 * Motor de reglas de CUC-02: le pasa cada hecho a todas las reglas y devuelve una detección
 * por cada regla incumplida (SAD, CUC-02: un caso por regla incumplida).
 *
 * No guarda nada ni abre casos: eso lo hace quien lo llama, usando la clave de cada detección
 * para no duplicar. Un vehículo que no está en el registro no se evalúa, porque el caso
 * necesita una empresa a la que notificar.
 */
public class DetectionEngine {

    private final List<ViolationRule> rules;

    public DetectionEngine(List<ViolationRule> rules) {
        this.rules = List.copyOf(rules);
    }

    // Falta la regla de desvío de ruta: necesita las coordenadas del origen y el destino de la
    // Guía, que hoy son texto
    public static DetectionEngine withDefaultRules() {
        return new DetectionEngine(List.of(
                new UnauthorizedVehicleRule(),
                new ExcessWeightRule(),
                new NoWaybillRule()));
    }

    public List<Detection> detect(Fact fact, DetectionContext context) {
        return rules.stream()
                .map(rule -> rule.evaluate(fact, context))
                .flatMap(Optional::stream)
                .toList();
    }
}
