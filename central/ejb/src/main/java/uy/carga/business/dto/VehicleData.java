package uy.carga.business.dto;

import java.io.Serializable;
import java.time.LocalDate;
import lombok.Getter;
import lombok.Setter;

/** Cuerpo de alta y modificación de un vehículo. La empresa sale de la sesión, no de acá. */
@Getter
@Setter
public class VehicleData implements Serializable {

    private static final long serialVersionUID = 1L;

    private String licensePlate;
    private String brand;
    private String model;
    private Double tareWeightKg;
    private Double loadCapacityKg;
    private String configuration;
    private String pncNumber;
    private LocalDate pncValidUntil;
    private LocalDate itvValidUntil;
}
