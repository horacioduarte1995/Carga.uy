package uy.carga.business.dto;

import java.time.LocalDate;
import uy.carga.business.PermitStatus;

/**
 * Un vehículo con la vigencia de su PNC y su ITV, como lo fiscaliza el funcionario (RF-08). Los
 * estados se calculan al día de hoy en Uruguay. companyName es el nombre público si lo tiene; si
 * no, la razón social.
 */
public record VehiclePermitView(
        Long vehicleId,
        Long companyId,
        String companyName,
        String licensePlate,
        String brand,
        String model,
        String pncNumber,
        LocalDate pncValidUntil,
        PermitStatus pncStatus,
        LocalDate itvValidUntil,
        PermitStatus itvStatus) {
}
