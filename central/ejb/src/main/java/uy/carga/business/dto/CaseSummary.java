package uy.carga.business.dto;

import jakarta.json.bind.annotation.JsonbProperty;
import java.time.Instant;
import java.time.LocalDate;
import uy.carga.domain.InspectionCaseStatus;
import uy.carga.domain.ViolationType;

public class CaseSummary {

    private final Long id;
    private final ViolationType type;
    private final InspectionCaseStatus status;
    private final Long version;
    private final Long companyId;
    private final String companyName;
    private final Long vehicleId;
    private final String licensePlate;
    private final LocalDate notificationDate;
    private final Instant resolvedAt;
    private final String resolvedBy;

    public CaseSummary(
            Long id,
            ViolationType type,
            InspectionCaseStatus status,
            Long version,
            Long companyId,
            String companyName,
            Long vehicleId,
            String licensePlate,
            LocalDate notificationDate,
            Instant resolvedAt,
            String resolvedBy) {
        this.id = id;
        this.type = type;
        this.status = status;
        this.version = version;
        this.companyId = companyId;
        this.companyName = companyName;
        this.vehicleId = vehicleId;
        this.licensePlate = licensePlate;
        this.notificationDate = notificationDate;
        this.resolvedAt = resolvedAt;
        this.resolvedBy = resolvedBy;
    }

    public Long getId() {
        return id;
    }

    @JsonbProperty("tipo")
    public ViolationType getType() {
        return type;
    }

    @JsonbProperty("estado")
    public InspectionCaseStatus getStatus() {
        return status;
    }

    public Long getVersion() {
        return version;
    }

    @JsonbProperty("empresaId")
    public Long getCompanyId() {
        return companyId;
    }

    /** Razón social. Nula si el caso no tiene empresa o el nombre está vacío. */
    @JsonbProperty("empresa")
    public String getCompanyName() {
        return companyName;
    }

    @JsonbProperty("vehiculoId")
    public Long getVehicleId() {
        return vehicleId;
    }

    @JsonbProperty("matricula")
    public String getLicensePlate() {
        return licensePlate;
    }

    @JsonbProperty("fechaNotificacion")
    public LocalDate getNotificationDate() {
        return notificationDate;
    }

    /** Momento de la última acción RESOLVER de la auditoría. Nulo si el caso sigue abierto. */
    @JsonbProperty("fechaResolucion")
    public Instant getResolvedAt() {
        return resolvedAt;
    }

    /** Usuario de la auditoría que resolvió. Nulo si el caso sigue abierto. */
    @JsonbProperty("funcionario")
    public String getResolvedBy() {
        return resolvedBy;
    }
}
