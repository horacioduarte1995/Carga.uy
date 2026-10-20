package uy.carga.business.dto;

import jakarta.json.bind.annotation.JsonbProperty;
import java.time.LocalDate;
import uy.carga.domain.InspectionCaseStatus;
import uy.carga.domain.ViolationType;

public class CaseSummary {

    private final Long id;
    private final ViolationType type;
    private final InspectionCaseStatus status;
    private final Long version;
    private final Long companyId;
    private final Long vehicleId;
    private final LocalDate notificationDate;

    public CaseSummary(
            Long id,
            ViolationType type,
            InspectionCaseStatus status,
            Long version,
            Long companyId,
            Long vehicleId,
            LocalDate notificationDate) {
        this.id = id;
        this.type = type;
        this.status = status;
        this.version = version;
        this.companyId = companyId;
        this.vehicleId = vehicleId;
        this.notificationDate = notificationDate;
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

    @JsonbProperty("vehiculoId")
    public Long getVehicleId() {
        return vehicleId;
    }

    @JsonbProperty("fechaNotificacion")
    public LocalDate getNotificationDate() {
        return notificationDate;
    }
}
