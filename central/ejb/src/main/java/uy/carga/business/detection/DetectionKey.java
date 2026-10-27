package uy.carga.business.detection;

import java.time.LocalDate;

/**
 * Identifica el hecho que origina un caso, para que reprocesarlo no abra otro (AD-03: clave
 * única formada por el hecho y la regla). value() es lo que va a ir a una columna con índice
 * único. Hoy el vehículo se identifica por matrícula; al integrar con la entidad del caso
 * conviene usar el id del vehículo.
 */
public record DetectionKey(String rule, String fact) {

    // Para reglas que se cumplen en cada posición: un camión que reporta cada minuto abriría un
    // caso por posición, así que se agrupa por vehículo y día
    public static DetectionKey perVehicleAndDay(String rule, String licensePlate, LocalDate day) {
        return new DetectionKey(rule, licensePlate + "|" + day);
    }

    // Para reglas donde cada hecho es una infracción distinta, como cada pesaje
    public static DetectionKey perFact(String rule, String factId) {
        return new DetectionKey(rule, factId);
    }

    // Para reglas sobre el viaje entero: un camión desviado sigue reportando posiciones fuera de
    // la ruta, y todas son el mismo desvío
    public static DetectionKey perTrip(String rule, long waybillId) {
        return new DetectionKey(rule, "waybill-" + waybillId);
    }

    public String value() {
        return rule + "|" + fact;
    }
}
