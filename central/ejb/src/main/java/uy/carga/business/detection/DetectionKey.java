package uy.carga.business.detection;

import java.time.LocalDate;

/**
 * Identifica el hecho que origina un caso, para que reprocesarlo no abra otro (AD-03: clave
 * única formada por el hecho y la regla). value() es lo que va a ir a una columna con índice
 * único. Hoy el vehículo se identifica por matrícula; al integrar con la entidad del caso
 * conviene usar el id del vehículo.
 */
public record DetectionKey(String rule, String licensePlate, LocalDate day) {

    public String value() {
        return rule + "|" + licensePlate + "|" + day;
    }
}
