package uy.carga.business.dto;

import java.time.Instant;
import java.util.List;

/**
 * Lo que el funcionario consulta de una empresa (RF-07): sus usuarios y choferes, sus vehículos
 * con la vigencia del PNC y la ITV, y sus casos de fiscalización.
 */
public record CompanyDetailView(
        CompanyView company,
        List<User> users,
        List<Driver> drivers,
        List<VehicleView> vehicles,
        List<Case> cases) {

    /**
     * Ciudadano asociado a la empresa, con su rol (CITIZEN o DRIVER). pending: lo asoció un
     * funcionario y todavía no entró con gub.uy.
     */
    public record User(Long id, String name, String nationalId, String role, boolean pending) {
    }

    public record Driver(Long id, String name, String nationalId) {
    }

    public record Case(Long id, String type, String status, String licensePlate, Instant detectedAt) {
    }
}
