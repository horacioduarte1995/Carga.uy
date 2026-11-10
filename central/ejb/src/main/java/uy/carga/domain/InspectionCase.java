package uy.carga.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.io.Serializable;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Caso que resuelve CUC-03. CUC-02 no lo persiste: {@code LoggingCaseOpener} solo anota la
 * infracción. Al abrir el caso, estos datos salen de {@code Detection} y de {@code Fact}:
 * {@code detectionKey} es {@code detection.key().value()}, {@code evidence} es
 * {@code detection.summary()} y {@code detectedAt} es {@code fact.measuredAt()}.
 * La fecha de notificación no se lee por el getter: el único acceso es {@link CaseNotificationDate}.
 */
@Entity
@Table(name = "inspection_case")
public class InspectionCase implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "violation_type", nullable = false, length = 40)
    private ViolationType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private InspectionCaseStatus status;

    @Version
    private Long version;

    @ManyToOne(optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @ManyToOne(optional = false)
    @JoinColumn(name = "vehicle_id", nullable = false)
    private Vehicle vehicle;

    /**
     * Guía del viaje que originó el caso, si se la pudo determinar. Nula en VIAJE_SIN_GUIA, cuando
     * la guía no se encontró o era ambigua, y en los casos anteriores a esta columna.
     */
    @ManyToOne
    @JoinColumn(name = "waybill_id")
    private Waybill waybill;

    @Column(name = "notification_date")
    private LocalDate notificationDate;

    /** {@code Detection.key().value()}: regla, hecho y, si aplica, día. Índice único (AD-03). */
    @Column(name = "detection_key", unique = true, length = 200)
    private String detectionKey;

    /** {@code Detection.summary()}: texto que ve el funcionario y la empresa. */
    @Column(length = 2000)
    private String evidence;

    /** {@code Fact.measuredAt()}: momento de la posición o del pesaje que originó el caso. */
    @Column(name = "detected_at")
    private Instant detectedAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public ViolationType getType() {
        return type;
    }

    public void setType(ViolationType type) {
        this.type = type;
    }

    public InspectionCaseStatus getStatus() {
        return status;
    }

    public void setStatus(InspectionCaseStatus status) {
        this.status = status;
    }

    public Long getVersion() {
        return version;
    }

    public void setVersion(Long version) {
        this.version = version;
    }

    public Company getCompany() {
        return company;
    }

    public void setCompany(Company company) {
        this.company = company;
    }

    public Vehicle getVehicle() {
        return vehicle;
    }

    public void setVehicle(Vehicle vehicle) {
        this.vehicle = vehicle;
    }

    public Waybill getWaybill() {
        return waybill;
    }

    public void setWaybill(Waybill waybill) {
        this.waybill = waybill;
    }

    public void setNotificationDate(LocalDate notificationDate) {
        this.notificationDate = notificationDate;
    }

    LocalDate getNotificationDate() {
        return notificationDate;
    }

    public String getDetectionKey() {
        return detectionKey;
    }

    public void setDetectionKey(String detectionKey) {
        this.detectionKey = detectionKey;
    }

    public String getEvidence() {
        return evidence;
    }

    public void setEvidence(String evidence) {
        this.evidence = evidence;
    }

    public Instant getDetectedAt() {
        return detectedAt;
    }

    public void setDetectedAt(Instant detectedAt) {
        this.detectedAt = detectedAt;
    }
}
