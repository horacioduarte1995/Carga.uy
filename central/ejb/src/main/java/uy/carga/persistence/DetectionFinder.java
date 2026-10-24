package uy.carga.persistence;

import uy.carga.domain.Vehicle;

import java.time.LocalDate;
import java.util.Optional;

/**
 * Lo que el motor de fiscalización (CUC-02) necesita saber de la base sobre el vehículo de una
 * posición: sus datos declarados y si tiene una Guía asignada ese día.
 */
public interface DetectionFinder {

    /** El vehículo con esa matrícula, o vacío si no está registrado o hay más de uno. */
    Optional<Vehicle> findVehicle(String licensePlate);

    /** Si el vehículo tiene al menos una Guía asignada o en curso ese día, en hora de Uruguay. */
    boolean hasWaybillOn(String licensePlate, LocalDate day);
}
