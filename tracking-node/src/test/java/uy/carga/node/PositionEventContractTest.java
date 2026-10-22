package uy.carga.node;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.networknt.schema.JsonSchema;
import com.networknt.schema.JsonSchemaFactory;
import com.networknt.schema.SchemaValidatorsConfig;
import com.networknt.schema.SpecVersion;
import com.networknt.schema.ValidationMessage;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import uy.carga.node.domain.Coordinates;
import uy.carga.node.domain.PositionEvent;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * El mensaje que publica el nodo cumple el contrato. Se prueba con el ObjectMapper que inyecta
 * Quarkus, que es el mismo que usa ArtemisPublisher: si un día cambia su configuración por
 * defecto, esta prueba lo detecta.
 *
 * El esquema se lee de contracts/, el mismo archivo que valida la prueba del central: no hay
 * copias que puedan quedar desfasadas.
 */
@QuarkusTest
class PositionEventContractTest {

    // Relativo a tracking-node/: el esquema vive en la raíz del monorepo
    private static final Path SCHEMA = Path.of("..", "contracts", "position-event.schema.json");

    private static JsonSchema schema;

    private static final PositionEvent POSITION = new PositionEvent("3f2a9c1e-7b4d-4e8a-9f10-2c6d5e8b1a47", "SBA1234",
            Instant.parse("2026-10-01T14:00:00Z"), new Coordinates(-34.9, -56.16),
            Instant.parse("2026-10-01T14:00:01.123Z"));

    @Inject
    ObjectMapper json;

    @BeforeAll
    static void loadSchema() throws IOException {
        // En 2020-12 "format" solo anota; sin esto un date-time mal escrito pasaría igual
        SchemaValidatorsConfig config = SchemaValidatorsConfig.builder().formatAssertionsEnabled(true).build();
        try (InputStream in = Files.newInputStream(SCHEMA)) {
            schema = JsonSchemaFactory.getInstance(SpecVersion.VersionFlag.V202012).getSchema(in, config);
        }
    }

    @Test
    void publishedMessageMatchesTheContract() throws IOException {
        assertEquals(Set.of(), validate(json, POSITION));
    }

    // Muestra que la prueba muerde: con la configuración por defecto de Jackson (no la de
    // Quarkus), los Instant salen como número y el central no los podría leer
    @Test
    void contractRejectsInstantsWrittenAsNumbers() throws IOException {
        ObjectMapper defaults = json.copy().enable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        assertFalse(validate(defaults, POSITION).isEmpty());
    }

    @Test
    void contractRequiresReceivedAt() throws IOException {
        assertFalse(validate(json, POSITION.withReceivedAt(null)).isEmpty());
    }

    // El esquema y la validación del nodo tienen que decir lo mismo
    @Test
    void contractRejectsIdsThatAreNotUuids() throws IOException {
        PositionEvent notUuid = new PositionEvent("3f2a-1", POSITION.licensePlate(), POSITION.measuredAt(),
                POSITION.coordinates(), POSITION.receivedAt());
        assertFalse(validate(json, notUuid).isEmpty());
    }

    @Test
    void contractRejectsLicensePlatesOver255() throws IOException {
        PositionEvent longPlate = new PositionEvent(POSITION.id(), "x".repeat(256), POSITION.measuredAt(),
                POSITION.coordinates(), POSITION.receivedAt());
        assertFalse(validate(json, longPlate).isEmpty());
    }

    private static Set<ValidationMessage> validate(ObjectMapper json, PositionEvent position) throws IOException {
        JsonNode message = json.readTree(json.writeValueAsString(position));
        return schema.validate(message);
    }
}
