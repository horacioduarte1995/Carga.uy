package uy.carga.nodo.http;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectReader;
import io.quarkus.logging.Log;
import io.quarkus.runtime.annotations.RegisterForReflection;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.faulttolerance.exceptions.CircuitBreakerOpenException;
import org.jboss.resteasy.reactive.RestResponse;
import uy.carga.nodo.NodoConfig;
import uy.carga.nodo.batch.BatchResult;
import uy.carga.nodo.batch.BatchValidator;
import uy.carga.nodo.batch.Rejection;
import uy.carga.nodo.jms.CircuitBreakerPublisher;
import uy.carga.nodo.jms.PublishException;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.Instant;
import java.util.List;

/**
 * POST /positions: un lote de hasta maxBatch posiciones del celular (R1). Una posición sola es
 * un lote de una.
 *
 * 202: se publicaron las válidas; las rechazadas vuelven con su motivo.
 * 400: el cuerpo no es un array JSON, o trae algo más después del array.
 * 413: el lote supera maxBatch.
 * 503: no se pudo confirmar la publicación; el celular reintenta el lote entero con los mismos
 *      ids. Casi siempre no se publicó nada, pero si el broker hizo el commit y se perdió su
 *      respuesta, el lote ya está en la cola: el central descarta los repetidos por id (R3).
 *
 * El cuerpo llega como InputStream y se parsea acá, no como parámetro JsonNode: con JsonNode, si
 * el JSON está mal formado Quarkus responde 400 sin el {"error": ...} que espera el celular, y
 * para cambiarlo habría que mapear una WebApplicationException mirando su causa, que es un
 * detalle interno de quarkus-rest-jackson y no está documentado.
 *
 * El 405 para otros métodos lo da Quarkus REST solo. Como el método devuelve un tipo que no es
 * reactivo, Quarkus lo corre en un hilo del pool de workers y no en el event loop: publicar
 * en JMS bloquea.
 */
@Path("/positions")
public class PositionsResource {

    // Registradas para el nativo por lo mismo que Rejection: Jackson las escribe por reflexión
    @RegisterForReflection
    record BatchResponse(int accepted, List<Rejection> rejected) { }

    @RegisterForReflection
    record ErrorResponse(String error) { }

    private final ObjectReader json;
    private final BatchValidator validator;
    private final CircuitBreakerPublisher publisher;
    private final NodoConfig config;

    public PositionsResource(ObjectMapper json, BatchValidator validator, CircuitBreakerPublisher publisher, NodoConfig config) {
        // Jackson por defecto lee el primer valor y descarta lo que sigue: "[...] basura" se
        // publicaba con 202. Un lector propio acota el cambio a este endpoint.
        this.json = json.reader().with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
        this.validator = validator;
        this.publisher = publisher;
        this.config = config;
    }

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public RestResponse<Object> publish(InputStream body) {
        JsonNode batch;
        try {
            batch = json.readTree(body);
        } catch (JsonProcessingException e) {
            return response(RestResponse.Status.BAD_REQUEST, new ErrorResponse("JSON mal formado"));
        } catch (IOException e) {
            // Se cortó la conexión a mitad del cuerpo: no hay a quién responderle
            throw new UncheckedIOException(e);
        }
        // Un cuerpo vacío o un objeto suelto son JSON válido, pero no son un lote
        if (batch == null || !batch.isArray()) {
            return response(RestResponse.Status.BAD_REQUEST, new ErrorResponse("se esperaba un array de posiciones"));
        }
        if (batch.size() > config.maxBatch()) {
            return response(RestResponse.Status.PAYLOAD_TOO_LARGE,
                    new ErrorResponse("más de " + config.maxBatch() + " posiciones; mandarlas en lotes"));
        }

        BatchResult result = validator.validate(batch, Instant.now());
        for (Rejection rejection : result.rejected()) {
            Log.infof("event=%s rejected reason=\"%s\"", rejection.id(), rejection.reason());
        }
        if (!result.accepted().isEmpty()) {
            try {
                publisher.publish(result.accepted());
            } catch (PublishException | CircuitBreakerOpenException e) {
                Log.warnf("batch_size=%d confirmed=false cause=\"%s\"", result.accepted().size(), causes(e));
                return response(RestResponse.Status.SERVICE_UNAVAILABLE,
                        new ErrorResponse("no se pudo confirmar la publicación; reintentar el lote con los mismos ids"));
            }
        }
        return response(RestResponse.Status.ACCEPTED, new BatchResponse(result.accepted().size(), result.rejected()));
    }

    private static RestResponse<Object> response(RestResponse.Status status, Object body) {
        return RestResponse.status(status, body);
    }

    // La causa de fondo (conexión rechazada, timeout, credenciales) suele venir anidada
    private static String causes(Throwable e) {
        StringBuilder text = new StringBuilder(String.valueOf(e.getMessage()));
        for (Throwable cause = e.getCause(); cause != null; cause = cause.getCause()) {
            text.append(" <- ").append(cause.getMessage());
        }
        return text.toString();
    }
}
