package uy.carga.business.dto;

import java.time.LocalDate;
import uy.carga.domain.InspectionCaseStatus;
import uy.carga.domain.ViolationType;

/**
 * Caso, descargo y versión. La evidencia por tipo todavía no está modelada.
 */
public class CaseDetail {

    private final Long id;
    private final ViolationType type;
    private final InspectionCaseStatus status;
    private final Long version;
    private final Long companyId;
    private final Long vehicleId;
    private final LocalDate notificationDate;
    private final String defense;

    public CaseDetail(
            Long id,
            ViolationType type,
            InspectionCaseStatus status,
            Long version,
            Long companyId,
            Long vehicleId,
            LocalDate notificationDate,
            String defense) {
        this.id = id;
        this.type = type;
        this.status = status;
        this.version = version;
        this.companyId = companyId;
        this.vehicleId = vehicleId;
        this.notificationDate = notificationDate;
        this.defense = defense;
    }

    public Long getId() {
        return id;
    }

    public ViolationType getType() {
        return type;
    }

    public InspectionCaseStatus getStatus() {
        return status;
    }

    public Long getVersion() {
        return version;
    }

    public Long getCompanyId() {
        return companyId;
    }

    public Long getVehicleId() {
        return vehicleId;
    }

    public LocalDate getNotificationDate() {
        return notificationDate;
    }

    public String getDefense() {
        return defense;
    }
}
