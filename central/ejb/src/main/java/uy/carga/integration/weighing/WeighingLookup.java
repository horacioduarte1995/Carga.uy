package uy.carga.integration.weighing;

import uy.carga.business.detection.Fact;

import java.util.List;

/**
 * Resultado de pedir pesajes. Unavailable no es lo mismo que una lista vacía: vacía quiere decir
 * que el vehículo no pasó por ninguna balanza ese día; Unavailable, que no se sabe, y quien
 * consulta tiene que volver a intentarlo más tarde en vez de dar el día por revisado.
 */
public sealed interface WeighingLookup {

    record Found(List<Fact.Weighing> weighings) implements WeighingLookup {
    }

    record Unavailable(String reason) implements WeighingLookup {
    }
}
