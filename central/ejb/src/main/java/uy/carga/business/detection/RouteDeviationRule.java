package uy.carga.business.detection;

import java.util.Optional;

/**
 * Regla "desvío de ruta" (letra, Fiscalización Automática): la posición se aparta de la ruta
 * prevista de la Guía. Esa ruta es la polilínea que GraphHopper calculó al asignar el vehículo,
 * guardada en PostGIS. No es la línea recta entre el origen y el destino.
 *
 * Criterio: la distancia a esa línea supera la tolerancia que fija el administrador en el
 * backoffice (RF-14, AC025). Si nunca la cambió, son 500 metros: alcanza para el error del GPS y
 * no marca un carril de al lado. Un caso por
 * viaje: si el camión sigue desviado, las posiciones siguientes no abren otro.
 *
 * Con varias Guías ese día no se sabe de cuál es la posición, así que es desvío solo si se aparta
 * de todas: DetectionFinder devuelve la ruta más cercana. Sin ruta prevista todavía, no se evalúa.
 */
public class RouteDeviationRule implements ViolationRule {

    public static final String RULE = "ROUTE_DEVIATION";

    @Override
    public Optional<Detection> evaluate(Fact fact, DetectionContext context) {
        DetectionContext.RouteDetour route = context.route();
        if (!(fact instanceof Fact.Position position) || position.coordinates() == null || route == null) {
            return Optional.empty();
        }
        double tolerance = context.thresholds().routeDeviationToleranceMeters();
        if (route.distanceMeters() <= tolerance) {
            return Optional.empty();
        }
        String summary = "Vehículo " + context.vehicle().licensePlate() + " con actividad el "
                + DetectionFormats.dateTime(fact.measuredAt()) + " (" + fact.description() + ", en "
                + DetectionFormats.coordinates(position.coordinates()) + ") a "
                + DetectionFormats.distance(route.distanceMeters()) + " de la ruta prevista de la Guía de "
                + route.origin() + " a " + route.destination() + ". La tolerancia es "
                + DetectionFormats.distance(tolerance) + ".";
        return Optional.of(new Detection(RULE, DetectionKey.perTrip(RULE, route.waybillId()), summary,
                route.waybillId()));
    }
}
