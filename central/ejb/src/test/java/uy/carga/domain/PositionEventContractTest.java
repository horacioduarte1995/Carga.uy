package uy.carga.domain;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.networknt.schema.JsonSchema;
import com.networknt.schema.JsonSchemaFactory;
import com.networknt.schema.SchemaValidatorsConfig;
import com.networknt.schema.SpecVersion;
import jakarta.json.bind.Jsonb;
import jakarta.json.bind.JsonbBuilder;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * El central lee lo que dice contracts/position-event.schema.json. El nodo tracking tiene su
 * propia clase y su propia prueba contra el mismo esquema: no comparten código.
 */
class PositionEventContractTest {

    // Relativo a central/ejb: el esquema vive en la raíz del monorepo
    private static final Path SCHEMA = Path.of("..", "..", "contracts", "position-event.schema.json");

    private static JsonNode schemaJson;
    private static JsonSchema schema;
    // El mismo JsonbBuilder.create() que produce GeneralConfig para el MDB
    private static Jsonb jsonb;

    @BeforeAll
    static void load() throws IOException {
        schemaJson = new ObjectMapper().readTree(SCHEMA.toFile());
        // En 2020-12 "format" solo anota; sin esto un date-time mal escrito pasaría igual
        SchemaValidatorsConfig config = SchemaValidatorsConfig.builder().formatAssertionsEnabled(true).build();
        schema = JsonSchemaFactory.getInstance(SpecVersion.VersionFlag.V202012).getSchema(schemaJson, config);
        jsonb = JsonbBuilder.create();
    }

    @AfterAll
    static void close() throws Exception {
        jsonb.close();
    }

    @Test
    void centralReadsTheContractExample() {
        JsonNode example = schemaJson.get("examples").get(0);
        assertEquals(Set.of(), schema.validate(example));

        PositionEvent event = jsonb.fromJson(example.toString(), PositionEvent.class);

        assertEquals("3f2a9c1e-7b4d-4e8a-9f10-2c6d5e8b1a47", event.id());
        assertEquals("SBA1234", event.licensePlate());
        assertEquals(Instant.parse("2026-10-01T14:00:00Z"), event.measuredAt());
        assertEquals(-34.9, event.coordinates().latitude());
        assertEquals(-56.16, event.coordinates().longitude());
        assertEquals(Instant.parse("2026-10-01T14:00:01.123Z"), event.receivedAt());
    }

    @Test
    void centralClassMatchesTheContract() throws IOException {
        PositionEvent event = new PositionEvent("3f2a9c1e-7b4d-4e8a-9f10-2c6d5e8b1a47", "SBA1234", Instant.parse("2026-10-01T14:00:00Z"),
                new Coordinates(-34.9, -56.16), Instant.parse("2026-10-01T14:00:01.123Z"));

        JsonNode message = new ObjectMapper().readTree(jsonb.toJson(event));

        assertEquals(Set.of(), schema.validate(message));
    }
}
