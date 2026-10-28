package uy.carga.persistence;

import uy.carga.domain.Coordinates;
import uy.carga.domain.Vehicle;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Lo que el motor de fiscalización (CUC-02) necesita saber de la base sobre el vehículo de una
 * posición o un pesaje: sus datos declarados y si tiene una Guía asignada ese día. Y, para pedir
 * los pesajes, qué viajes hay ese día.
 */
public interface DetectionFinder {

    /** El vehículo con esa matrícula, o vacío si no está registrado o hay más de uno. */
    Optional<Vehicle> findVehicle(String licensePlate);

    /** Si el vehículo tiene al menos una Guía asignada o en curso ese día, en hora de Uruguay. */
    boolean hasWaybillOn(String licensePlate, LocalDate day);

    /** Las Guías asignadas o en curso de ese día, con la matrícula de su vehículo. */
    List<ActiveTrip> activeTripsOn(LocalDate day);

    /**
     * El recorrido de la Guía del vehículo ese día, medido desde una posición: la distancia directa
     * del origen al destino y la que hay pasando por la posición, en metros. Si tiene varias, la que
     * menos se alarga pasando por la posición. Vacío si no tiene Guía ese día con origen y destino
     * del catálogo.
     */
    Optional<TripRoute> tripRouteOn(String licensePlate, LocalDate day, Coordinates position);

    record ActiveTrip(long waybillId, String licensePlate) {
    }

    record TripRoute(long waybillId, String origin, String destination, double directMeters,
                     double viaPositionMeters) {
    }
}
