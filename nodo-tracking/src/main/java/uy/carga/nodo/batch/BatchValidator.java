package uy.carga.nodo.batch;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import uy.carga.nodo.NodoConfig;
import uy.carga.nodo.domain.PositionEvent;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Separa las posiciones válidas de las rechazadas (R1.3). Cada elemento del lote se convierte
 * por separado: si se leyera el array entero de una vez, un solo campo mal tipado haría
 * fallar el lote completo y el celular lo reintentaría para siempre.
 *
 * El ObjectMapper y el Validator los inyecta Quarkus (CDI con ArC), ya configurados.
 */
@ApplicationScoped
public class BatchValidator {

    private final ObjectMapper json;
    private final Validator validator;
    private final NodoConfig config;

    public BatchValidator(ObjectMapper json, Validator validator, NodoConfig config) {
        this.json = json;
        this.validator = validator;
        this.config = config;
    }

    public BatchResult validate(JsonNode batch, Instant receivedAt) {
        List<PositionEvent> accepted = new ArrayList<>();
        List<Rejection> rejected = new ArrayList<>();
        for (JsonNode node : batch) {
            String id = node.path("id").isTextual() ? node.get("id").asText() : null;
            String reason;
            PositionEvent position = null;
            try {
                position = json.treeToValue(node, PositionEvent.class);
                reason = reasonToReject(position, receivedAt);
            } catch (JsonMappingException e) {
                reason = "formato inválido en " + fieldPath(e);
            } catch (JsonProcessingException | IllegalArgumentException e) {
                reason = "formato inválido";
            }
            if (reason == null) {
                accepted.add(position.withReceivedAt(receivedAt));
            } else {
                rejected.add(new Rejection(id, reason));
            }
        }
        return new BatchResult(accepted, rejected);
    }

    private String reasonToReject(PositionEvent position, Instant receivedAt) {
        if (position == null) {
            return "posición vacía";
        }
        String violations = validator.validate(position).stream()
                .map(ConstraintViolation::getMessage)
                .sorted()
                .collect(Collectors.joining("; "));
        if (!violations.isEmpty()) {
            return violations;
        }
        // R2.4: el celular puede tener la hora mal si el usuario apagó la sincronización
        if (position.measuredAt().isAfter(receivedAt.plus(config.futureTolerance()))) {
            return "measuredAt en el futuro";
        }
        return null;
    }

    private static String fieldPath(JsonMappingException e) {
        String path = e.getPath().stream()
                .map(JsonMappingException.Reference::getFieldName)
                .filter(Objects::nonNull)
                .collect(Collectors.joining("."));
        // Sin campo: el elemento no es un objeto (por ejemplo, un número suelto en el array)
        return path.isEmpty() ? "la posición" : path;
    }
}
