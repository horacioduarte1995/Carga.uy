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
import java.time.LocalDate;

/**
 * Núcleo provisorio del caso. CUC-02 puede reemplazar esta clase.
 * No detecta ni notifica: solo guarda los datos que CUC-03 necesita leer.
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
    private Empresa company;

    @ManyToOne(optional = false)
    @JoinColumn(name = "vehicle_id", nullable = false)
    private Vehiculo vehicle;

    @Column(name = "notification_date")
    private LocalDate notificationDate;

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

    public Empresa getCompany() {
        return company;
    }

    public void setCompany(Empresa company) {
        this.company = company;
    }

    public Vehiculo getVehicle() {
        return vehicle;
    }

    public void setVehicle(Vehiculo vehicle) {
        this.vehicle = vehicle;
    }

    public void setNotificationDate(LocalDate notificationDate) {
        this.notificationDate = notificationDate;
    }

    LocalDate getNotificationDate() {
        return notificationDate;
    }
}
