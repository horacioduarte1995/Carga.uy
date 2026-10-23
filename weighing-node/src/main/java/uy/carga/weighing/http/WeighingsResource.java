package uy.carga.weighing.http;

import io.quarkus.logging.Log;
import io.quarkus.runtime.annotations.RegisterForReflection;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import org.jboss.logging.MDC;
import org.jboss.resteasy.reactive.RestResponse;
import uy.carga.weighing.WeighingConfig;
import uy.carga.weighing.domain.Weighing;
import uy.carga.weighing.domain.WeighingList;
import uy.carga.weighing.store.WeighingStore;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * GET /api/v1/weighings: los pesajes de un vehículo en una fecha (contracts/weighing-node.openapi.yaml).
 * Es sincrónico, de pedido y respuesta (letra, integración con el Sistema de Balanzas).
 *
 * 200: los pesajes de ese día; si no hubo, la lista viene vacía.
 * 400: falta la matrícula, o la fecha o el tripId tienen un formato inválido.
 * 401: falta la clave del central o no es válida.
 * 503: el sistema de balanzas no está disponible (simulado con SIMULATE_UNAVAILABLE).
 *
 * La fecha y el tripId llegan como texto y se validan acá: con LocalDate o Long como
 * parámetro, un valor mal escrito daría 404, que es lo que manda JAX-RS, y no el 400 del
 * contrato.
 */
@Path("/api/v1/weighings")
public class WeighingsResource {

    @RegisterForReflection
    record ErrorResponse(String error) {
    }

    private final WeighingStore store;
    private final WeighingConfig config;

    public WeighingsResource(WeighingStore store, WeighingConfig config) {
        this.store = store;
        this.config = config;
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    public RestResponse<Object> find(@HeaderParam("X-Api-Key") String apiKey,
                                     @QueryParam("licensePlate") String licensePlate,
                                     @QueryParam("date") String date,
                                     @QueryParam("tripId") String tripId) {
        if (!isValidKey(apiKey)) {
            return error(RestResponse.Status.UNAUTHORIZED, "falta la clave del central o no es válida");
        }
        if (licensePlate == null || licensePlate.isBlank()) {
            return error(RestResponse.Status.BAD_REQUEST, "falta licensePlate");
        }
        LocalDate day;
        try {
            day = LocalDate.parse(date);
        } catch (NullPointerException | DateTimeParseException e) {
            return error(RestResponse.Status.BAD_REQUEST, "date tiene que tener el formato YYYY-MM-DD");
        }
        if (tripId != null && !tripId.matches("\\d+")) {
            return error(RestResponse.Status.BAD_REQUEST, "tripId tiene que ser un número");
        }

        simulateDelay();
        if (config.unavailable()) {
            Log.warn("consulta rechazada: sistema de balanzas no disponible (simulado)");
            return error(RestResponse.Status.SERVICE_UNAVAILABLE, "el sistema de balanzas no está disponible");
        }

        List<Weighing> weighings = store.find(licensePlate, day);
        // tripId no se interpreta: queda en el log para seguir la consulta del central (contrato)
        try {
            MDC.put("licensePlate", licensePlate);
            MDC.put("date", day.toString());
            MDC.put("tripId", tripId == null ? "" : tripId);
            MDC.put("found", weighings.size());
            Log.info("pesajes consultados");
        } finally {
            MDC.remove("licensePlate");
            MDC.remove("date");
            MDC.remove("tripId");
            MDC.remove("found");
        }
        return RestResponse.ok(new WeighingList(licensePlate, day, weighings));
    }

    // Comparación en tiempo constante: con equals, cuánto tarda en fallar dice cuántos
    // caracteres del comienzo están bien
    private boolean isValidKey(String apiKey) {
        return apiKey != null && MessageDigest.isEqual(
                apiKey.getBytes(StandardCharsets.UTF_8), config.apiKey().getBytes(StandardCharsets.UTF_8));
    }

    private void simulateDelay() {
        long millis = config.responseDelay().toMillis();
        if (millis <= 0) {
            return;
        }
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static RestResponse<Object> error(RestResponse.Status status, String message) {
        return RestResponse.status(status, new ErrorResponse(message));
    }
}
