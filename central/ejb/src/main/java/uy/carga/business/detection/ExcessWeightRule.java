package uy.carga.business.detection;

import java.util.Optional;

/**
 * Regla "exceso de carga" (letra, Fiscalización Automática): hay infracción si el pesaje de
 * una balanza supera el peso del vehículo más su capacidad de carga declarada. La tolerancia es
 * un porcentaje sobre lo declarado, para absorber el error de la balanza. La fija el
 * administrador en el backoffice (RF-14, AC025); si nunca la cambió, es 5. Solo aplica a pesajes.
 *
 * Si el vehículo no tiene declarados el peso o la capacidad, no se evalúa: no hay contra qué
 * comparar, y abrir un caso sería acusar sin evidencia.
 *
 * Un caso por pesaje: cada pesaje es un hecho distinto, y reprocesar el mismo no abre otro.
 */
public class ExcessWeightRule implements ViolationRule {

    public static final String RULE = "EXCESS_WEIGHT";

    @Override
    public Optional<Detection> evaluate(Fact fact, DetectionContext context) {
        if (!(fact instanceof Fact.Weighing weighing)) {
            return Optional.empty();
        }
        VehicleSnapshot vehicle = context.vehicle();
        if (vehicle.tareWeightKg() == null || vehicle.loadCapacityKg() == null) {
            return Optional.empty();
        }
        double declared = vehicle.tareWeightKg() + vehicle.loadCapacityKg();
        double tolerance = context.thresholds().excessWeightTolerancePercent();
        // Se compara multiplicando por 100 en lugar de calcular declared * 1.05: con decimales,
        // 40000 * 1.05 puede no dar exactamente 42000 y el pesaje justo en el límite fallaría
        if (weighing.grossWeightKg() * 100 <= declared * (100 + tolerance)) {
            return Optional.empty();
        }
        double limit = declared * (100 + tolerance) / 100;
        String summary = "Vehículo " + weighing.licensePlate() + " pesó "
                + DetectionFormats.kilograms(weighing.grossWeightKg()) + " el "
                + DetectionFormats.dateTime(weighing.measuredAt()) + " (" + weighing.description() + "). "
                + "Declarado: " + DetectionFormats.kilograms(declared)
                + " (peso " + DetectionFormats.kilograms(vehicle.tareWeightKg())
                + " + capacidad " + DetectionFormats.kilograms(vehicle.loadCapacityKg()) + "); con "
                + DetectionFormats.percent(tolerance) + " de tolerancia el límite es "
                + DetectionFormats.kilograms(limit) + ". Exceso sobre lo declarado: "
                + DetectionFormats.kilograms(weighing.grossWeightKg() - declared) + ".";
        return Optional.of(new Detection(RULE, DetectionKey.perFact(RULE, weighing.id()), summary));
    }
}
