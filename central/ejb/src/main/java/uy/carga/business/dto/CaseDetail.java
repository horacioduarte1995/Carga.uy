package uy.carga.business.dto;

import jakarta.json.bind.annotation.JsonbProperty;
import java.time.Instant;
import java.time.LocalDate;
import uy.carga.domain.InspectionCaseStatus;
import uy.carga.domain.ViolationType;

/**
 * Caso, evidencia, descargo y versión. La evidencia es el texto que guardó el motor al detectar.
 */
public class CaseDetail {

    private final Long id;
    private final ViolationType type;
    private final InspectionCaseStatus status;
    private final Long version;
    private final Long companyId;
    private final String companyName;
    private final Long vehicleId;
    private final String licensePlate;
    private final LocalDate notificationDate;
    private final String evidence;
    private final String defense;
    private final String grounds;
    private final Instant resolvedAt;
    private final String resolvedBy;
    private final Long waybillId;
    private final LocalDate deadlineDate;
    private final boolean deadlineOpen;

    public CaseDetail(
            Long id,
            ViolationType type,
            InspectionCaseStatus status,
            Long version,
            Long companyId,
            String companyName,
            Long vehicleId,
            String licensePlate,
            LocalDate notificationDate,
            String evidence,
            String defense,
            String grounds,
            Instant resolvedAt,
            String resolvedBy,
            Long waybillId,
            LocalDate deadlineDate,
            boolean deadlineOpen) {
        this.id = id;
        this.type = type;
        this.status = status;
        this.version = version;
        this.companyId = companyId;
        this.companyName = companyName;
        this.vehicleId = vehicleId;
        this.licensePlate = licensePlate;
        this.notificationDate = notificationDate;
        this.evidence = evidence;
        this.defense = defense;
        this.grounds = grounds;
        this.resolvedAt = resolvedAt;
        this.resolvedBy = resolvedBy;
        this.waybillId = waybillId;
        this.deadlineDate = deadlineDate;
        this.deadlineOpen = deadlineOpen;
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

    @JsonbProperty("evidencia")
    public String getEvidence() {
        return evidence;
    }

    @JsonbProperty("descargo")
    public String getDefense() {
        return defense;
    }

    @JsonbProperty("fundamento")
    public String getGrounds() {
        return grounds;
    }

    @JsonbProperty("fechaResolucion")
    public Instant getResolvedAt() {
        return resolvedAt;
    }

    @JsonbProperty("funcionario")
    public String getResolvedBy() {
        return resolvedBy;
    }

    @JsonbProperty("guiaId")
    public Long getWaybillId() {
        return waybillId;
    }

    @JsonbProperty("plazoHasta")
    public LocalDate getDeadlineDate() {
        return deadlineDate;
    }

    @JsonbProperty("plazoVigente")
    public boolean isDeadlineOpen() {
        return deadlineOpen;
    }
}
