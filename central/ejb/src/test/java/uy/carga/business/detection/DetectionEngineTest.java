package uy.carga.business.detection;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DetectionEngineTest {

    private static final String PLATE = "SBA1234";
    // 15/10/2026 a las 14:00 en Uruguay (UTC-3)
    private static final Instant OCT_15_AFTERNOON = Instant.parse("2026-10-15T17:00:00Z");
    private static final LocalDate VALID = LocalDate.of(2027, 1, 1);
    private static final LocalDate EXPIRED = LocalDate.of(2026, 9, 30);
    private static final DetectionContext.Thresholds FIVE_PERCENT = new DetectionContext.Thresholds(5);

    private final DetectionEngine engine = DetectionEngine.withDefaultRules();

    @Test
    void oneDetectionPerBrokenRule() {
        // Pesaje de 46.500 kg con 40.000 declarados, ITV vencida y sin viaje en curso
        VehicleSnapshot truck = new VehicleSnapshot(PLATE, VALID, EXPIRED, 15000.0, 25000.0);
        Fact weighing = new Fact.Weighing("w1", PLATE, OCT_15_AFTERNOON, "Peaje Santa Lucía", 46500);

        List<Detection> detections = engine.detect(weighing, new DetectionContext(truck, false, FIVE_PERCENT));

        assertEquals(List.of("UNAUTHORIZED_VEHICLE", "EXCESS_WEIGHT", "NO_WAYBILL"), rules(detections));
    }

    @Test
    void aPositionOnlyGoesThroughTheRulesThatApply() {
        VehicleSnapshot truck = new VehicleSnapshot(PLATE, VALID, EXPIRED, 15000.0, 25000.0);
        Fact position = new Fact.Position("p1", PLATE, OCT_15_AFTERNOON);

        List<Detection> detections = engine.detect(position, new DetectionContext(truck, false, FIVE_PERCENT));

        assertEquals(List.of("UNAUTHORIZED_VEHICLE", "NO_WAYBILL"), rules(detections));
    }

    @Test
    void aCompliantFactHasNoDetections() {
        VehicleSnapshot truck = new VehicleSnapshot(PLATE, VALID, VALID, 15000.0, 25000.0);
        Fact weighing = new Fact.Weighing("w1", PLATE, OCT_15_AFTERNOON, "Peaje Santa Lucía", 39000);

        assertTrue(engine.detect(weighing, new DetectionContext(truck, true, FIVE_PERCENT)).isEmpty());
    }

    @Test
    void reprocessingTheSameFactGivesTheSameKeys() {
        // Base de la idempotencia (AD-03): con el índice único sobre la clave, el reproceso no
        // abre casos nuevos
        VehicleSnapshot truck = new VehicleSnapshot(PLATE, VALID, EXPIRED, 15000.0, 25000.0);
        Fact weighing = new Fact.Weighing("w1", PLATE, OCT_15_AFTERNOON, "Peaje Santa Lucía", 46500);
        DetectionContext context = new DetectionContext(truck, false, FIVE_PERCENT);

        assertEquals(keys(engine.detect(weighing, context)), keys(engine.detect(weighing, context)));
    }

    @Test
    void aNewRuleIsAddedWithoutTouchingTheEngine() {
        ViolationRule alwaysBroken = (fact, context) ->
                Optional.of(new Detection("TEST", DetectionKey.perFact("TEST", fact.id()), "siempre"));
        DetectionEngine custom = new DetectionEngine(List.of(alwaysBroken));
        VehicleSnapshot truck = new VehicleSnapshot(PLATE, VALID, VALID, null, null);

        List<Detection> detections = custom.detect(new Fact.Position("p1", PLATE, OCT_15_AFTERNOON),
                new DetectionContext(truck, true, FIVE_PERCENT));

        assertEquals(List.of("TEST"), rules(detections));
    }

    private static List<String> rules(List<Detection> detections) {
        return detections.stream().map(Detection::rule).toList();
    }

    private static List<String> keys(List<Detection> detections) {
        return detections.stream().map(detection -> detection.key().value()).toList();
    }
}
