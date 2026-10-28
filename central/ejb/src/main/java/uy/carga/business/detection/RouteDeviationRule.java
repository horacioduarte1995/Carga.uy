package uy.carga.business.detection;

import java.util.Optional;

/**
 * Regla "desvío de ruta" (letra, Fiscalización Automática): la ruta reportada por el tracking se
 * aparta significativamente del recorrido esperado entre el origen y el destino de la Guía.
 *
 * Criterio: cuánto más largo sería el viaje si pasara por la posición. Ir del origen a la
 * posición y de ahí al destino, contra ir directo: si es más de un X % más largo, es desvío. X
 * sale de ROUTE_DEVIATION_TOLERANCE_PERCENT (AC025); si no está, es 20. Los puntos que no son
 * desvío forman una elipse con focos en el origen y el destino: angosta cerca de ellos, ancha a
 * mitad de camino, y más grande cuanto más largo es el viaje, así que la misma tolerancia sirve
 * para un viaje corto y para uno largo.
 *
 * Se compara contra la línea recta y no contra la ruta por carretera, que el central no conoce.
 * Por eso la tolerancia es amplia: en el viaje de la demo, Montevideo a Paysandú, las posiciones
 * sobre la ruta dan menos de 2 %, ir por Fray Bentos da 10 % y por Colonia 19 %, y Rivera 118 %.
 *
 * Solo aplica a posiciones de un vehículo con Guía ese día. Con varias Guías ese día no se sabe de
 * qué viaje es la posición, así que es desvío solo si se aparta de todas (DetectionFinder da la más
 * cercana). Un caso por viaje: si el camión sigue desviado, sus posiciones siguientes no abren otro.
 */
public class RouteDeviationRule implements ViolationRule {

    public static final String RULE = "ROUTE_DEVIATION";

    @Override
    public Optional<Detection> evaluate(Fact fact, DetectionContext context) {
        DetectionContext.RouteDetour route = context.route();
        if (!(fact instanceof Fact.Position position) || position.coordinates() == null || route == null
                || route.directMeters() <= 0) {
            // Con origen y destino iguales no hay recorrido contra el que medir
            return Optional.empty();
        }
        double tolerance = context.thresholds().routeDeviationTolerancePercent();
        if (route.percent() <= tolerance) {
            return Optional.empty();
        }
        String summary = "Vehículo " + context.vehicle().licensePlate() + " con actividad el "
                + DetectionFormats.dateTime(fact.measuredAt()) + " (" + fact.description() + ", en "
                + DetectionFormats.coordinates(position.coordinates()) + ") fuera del recorrido de la Guía de "
                + route.origin() + " a " + route.destination() + ": pasar por ahí hace el viaje un "
                + DetectionFormats.percent(Math.round(route.percent())) + " más largo que ir directo ("
                + DetectionFormats.kilometers(route.directMeters()) + "), y la tolerancia es "
                + DetectionFormats.percent(tolerance) + ".";
        return Optional.of(new Detection(RULE, DetectionKey.perTrip(RULE, route.waybillId()), summary));
    }
}
