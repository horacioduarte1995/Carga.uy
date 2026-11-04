package uy.carga.integration.route;

import org.junit.jupiter.api.Test;
import uy.carga.business.WaybillRouteBean;
import uy.carga.domain.Vehicle;
import uy.carga.domain.Waybill;

import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RouteClientsTest {

    @Test
    void theAddressIsSearchedInsideTheLocality() {
        assertEquals("Rambla 25 de Agosto 123, Montevideo, Montevideo, Uruguay",
                PlaceGeocoder.queryOf("Rambla 25 de Agosto 123", "Montevideo", "Montevideo"));
    }

    @Test
    void nominatimCoordinatesAreReadFromTheFirstResult() {
        double[] point = PlaceGeocoder.parse("[{\"lat\":\"-34.9058\",\"lon\":\"-56.1913\"}]").orElseThrow();

        assertEquals(-34.9058, point[0]);
        assertEquals(-56.1913, point[1]);
    }

    @Test
    void anEmptyNominatimAnswerHasNoPoint() {
        assertTrue(PlaceGeocoder.parse("[]").isEmpty());
    }

    @Test
    void suggestionsKeepTheStreetNameAndThePoint() {
        String body = "[{\"lat\":\"-34.9052\",\"lon\":\"-56.2114\",\"category\":\"amenity\","
                + "\"display_name\":\"Rambla 25 de Agosto, Ciudad Vieja, Montevideo\"},"
                + "{\"lat\":\"-34.91\",\"lon\":\"-56.16\",\"display_name\":\"18 de Julio 500, Centro, Montevideo\"}]";

        List<PlaceGeocoder.Suggestion> hits = PlaceGeocoder.parseSuggestions(body);

        assertEquals(2, hits.size());
        assertEquals("Rambla 25 de Agosto, Ciudad Vieja, Montevideo", hits.get(0).label());
        assertEquals(-34.9052, hits.get(0).latitude());
        assertEquals(-56.2114, hits.get(0).longitude());
        assertEquals("18 de Julio 500, Centro, Montevideo", hits.get(1).label());
    }

    @Test
    void theWeightGoesToTheCustomModelInTonnes() {
        String body = PlannedRouteClient.requestBody(-56.16, -34.90, -58.08, -32.32, 35_500);

        assertTrue(body.contains("\"if\":\"max_weight < 35.500\""));
        assertTrue(body.contains("\"ch.disable\":true"));
    }

    @Test
    void graphHopperCoordinatesComeOutAsLongitudeLatitude() {
        List<double[]> points = PlannedRouteClient.parseCoordinates(
                "{\"paths\":[{\"points\":{\"coordinates\":[[-56.1,-34.9],[-57.2,-33.1]]}}]}");

        assertEquals(2, points.size());
        assertEquals(-56.1, points.get(0)[0]);
        assertEquals(-34.9, points.get(0)[1]);
    }

    // Respuesta real de GraphHopper (Montevideo a Las Piedras): después de las coordenadas trae
    // los intervalos de las indicaciones y los puntos de partida y llegada, que también son pares
    // de números y no son puntos de la ruta
    @Test
    void onlyTheRoutePointsAreRead() throws Exception {
        String body;
        try (InputStream in = getClass().getResourceAsStream("/graphhopper/route-montevideo-las-piedras.json")) {
            body = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }

        List<double[]> points = PlannedRouteClient.parseCoordinates(body);

        assertEquals(207, points.size());
        for (double[] point : points) {
            assertTrue(point[0] > -58.5 && point[0] < -53.0 && point[1] > -35.1 && point[1] < -30.0,
                    point[0] + ", " + point[1] + " no está en Uruguay");
        }
        assertEquals(-34.90, points.get(0)[1], 0.01);
        assertEquals(-34.73, points.get(points.size() - 1)[1], 0.01);
    }

    @Test
    void anUnreadableRouteHasNoPoints() {
        assertTrue(PlannedRouteClient.parseCoordinates("no es JSON").isEmpty());
        assertTrue(PlannedRouteClient.parseCoordinates("{\"paths\":[]}").isEmpty());
        assertTrue(PlannedRouteClient.parseCoordinates("{\"message\":\"Cannot find point 0\"}").isEmpty());
        assertTrue(PlannedRouteClient.parseCoordinates(null).isEmpty());
    }

    @Test
    void theTruckWeightIsTarePlusCargo() {
        Vehicle vehicle = new Vehicle();
        vehicle.setTareWeightKg(15_000d);
        Waybill waybill = new Waybill();
        waybill.setVolume(new BigDecimal("20000"));

        assertEquals(35_000, WaybillRouteBean.weightKg(vehicle, waybill));
    }
}
