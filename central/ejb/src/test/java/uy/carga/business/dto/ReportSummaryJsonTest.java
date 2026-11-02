package uy.carga.business.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.json.Json;
import jakarta.json.JsonObject;
import jakarta.json.JsonValue;
import jakarta.json.bind.Jsonb;
import jakarta.json.bind.JsonbBuilder;
import java.io.StringReader;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import uy.carga.business.dto.ReportSummary.EnabledTotals;
import uy.carga.business.dto.ReportSummary.IndustryVolume;
import uy.carga.business.dto.ReportSummary.InfractionBlock;
import uy.carga.business.dto.ReportSummary.Infractions;
import uy.carga.business.dto.ReportSummary.TripsInPeriod;
import uy.carga.business.dto.ReportSummary.TypeCount;
import uy.carga.domain.ViolationType;

/**
 * Cómo sale el reporte en JSON, que es el contrato con la pantalla (frontoffice/src/types.ts). Usa
 * el mismo JsonbBuilder.create() que PositionEventContractTest. El JsonbConfig del recurso en
 * WildFly no se prueba acá: eso solo se ve con el servidor levantado.
 */
class ReportSummaryJsonTest {

    private static Jsonb jsonb;

    @BeforeAll
    static void open() {
        jsonb = JsonbBuilder.create();
    }

    @AfterAll
    static void close() throws Exception {
        jsonb.close();
    }

    @Test
    void theSummaryKeepsTheFieldNamesOfTheRecords() {
        JsonObject json = toJson(new ReportSummary(
                new EnabledTotals(2, 3),
                List.of(new TripsInPeriod(LocalDate.of(2026, 10, 5), 4)),
                List.of(new IndustryVolume(7L, "Agropecuario", new BigDecimal("85000.00"))),
                new Infractions(block(1, 1, "1.0000"), block(2, 1, "0.5000"), block(3, 2, "0.6667"))));

        assertEquals(Set.of("enabled", "trips", "volumeByIndustry", "infractions"), json.keySet());
        assertEquals(Set.of("companies", "vehicles", "companyRows", "vehicleRows"),
                json.getJsonObject("enabled").keySet());
        assertEquals(Set.of("period", "trips"), json.getJsonArray("trips").getJsonObject(0).keySet());
        assertEquals(Set.of("industryId", "industry", "volume"),
                json.getJsonArray("volumeByIndustry").getJsonObject(0).keySet());
        JsonObject infractions = json.getJsonObject("infractions");
        assertEquals(Set.of("withWaybill", "withoutWaybill", "total"), infractions.keySet());
        assertEquals(Set.of("byType", "detected", "confirmed", "rate"), infractions.getJsonObject("total").keySet());
        assertEquals(Set.of("type", "count"),
                infractions.getJsonObject("total").getJsonArray("byType").getJsonObject(0).keySet());
    }

    @Test
    void theValuesKeepTheirJsonTypes() {
        JsonObject json = toJson(new ReportSummary(
                new EnabledTotals(2, 3),
                List.of(new TripsInPeriod(LocalDate.of(2026, 10, 5), 4)),
                List.of(new IndustryVolume(7L, "Agropecuario", new BigDecimal("85000.00"))),
                new Infractions(block(1, 1, "1.0000"), block(2, 1, "0.5000"), block(3, 2, "0.6667"))));

        // Los números de la base y las tasas salen como números JSON, no como texto
        assertEquals(2, json.getJsonObject("enabled").getInt("companies"));
        assertEquals(new BigDecimal("85000.00"),
                json.getJsonArray("volumeByIndustry").getJsonObject(0).getJsonNumber("volume").bigDecimalValue());
        assertEquals(new BigDecimal("0.6667"),
                json.getJsonObject("infractions").getJsonObject("total").getJsonNumber("rate").bigDecimalValue());
        // LocalDate como texto ISO y el enum por su nombre
        assertEquals("2026-10-05", json.getJsonArray("trips").getJsonObject(0).getString("period"));
        assertEquals("EXCESO_CARGA", json.getJsonObject("infractions").getJsonObject("withWaybill")
                .getJsonArray("byType").getJsonObject(0).getString("type"));
    }

    @Test
    void aNullTotalIsLeftOutOfTheJson() {
        String text = jsonb.toJson(new ReportSummary(new EnabledTotals(0, 0), List.of(), List.of(),
                new Infractions(block(0, 0, "0.0000"), block(0, 0, "0.0000"), null)));
        JsonObject infractions = Json.createReader(new StringReader(text)).readObject().getJsonObject("infractions");

        assertFalse(infractions.containsKey("total"), text);
        assertEquals(Set.of("withWaybill", "withoutWaybill"), infractions.keySet());
        assertFalse(text.contains("null"), text);
        // Las listas vacías sí salen: la pantalla las recorre
        assertTrue(Json.createReader(new StringReader(text)).readObject().get("trips").getValueType()
                == JsonValue.ValueType.ARRAY);
    }

    private static JsonObject toJson(ReportSummary summary) {
        return Json.createReader(new StringReader(jsonb.toJson(summary))).readObject();
    }

    private static InfractionBlock block(long detected, long confirmed, String rate) {
        return new InfractionBlock(List.of(new TypeCount(ViolationType.EXCESO_CARGA, detected)), detected, confirmed,
                new BigDecimal(rate));
    }
}
