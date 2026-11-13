package uy.carga.business.detection;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import uy.carga.business.CompanyNotificationText;
import uy.carga.domain.CompanyNotification;
import uy.carga.domain.CompanyNotificationType;
import uy.carga.domain.InspectionCase;
import uy.carga.persistence.CompanyNotificationDaoLocal;
import uy.carga.persistence.InspectionParameterDaoLocal;

/**
 * Bandeja interna de la empresa. Es el {@link CompanyNotifier} activo: si no puede guardar el
 * aviso, lanza y el caso queda detectado.
 */
@ApplicationScoped
public class InboxCompanyNotifier implements CompanyNotifier {

    private static final ZoneId URUGUAY = ZoneId.of("America/Montevideo");

    @Inject
    private CompanyNotificationDaoLocal notifications;

    @Inject
    private InspectionParameterDaoLocal parameters;

    public InboxCompanyNotifier() {
    }

    InboxCompanyNotifier(CompanyNotificationDaoLocal notifications, InspectionParameterDaoLocal parameters) {
        this.notifications = notifications;
        this.parameters = parameters;
    }

    @Override
    public void notifyCompany(InspectionCase inspectionCase) {
        Integer days = parameters.defenseDeadlineDays();
        if (days == null) {
            throw new IllegalStateException("Falta el parámetro de plazo de descargo.");
        }
        LocalDate today = LocalDate.now(URUGUAY);
        CompanyNotification notification = new CompanyNotification();
        notification.setCompany(inspectionCase.getCompany());
        notification.setInspectionCase(inspectionCase);
        notification.setType(CompanyNotificationType.CASO_GENERADO);
        notification.setMessage(CompanyNotificationText.generated(
                inspectionCase.getType(),
                inspectionCase.getEvidence(),
                inspectionCase.getDetectedAt(),
                today,
                days));
        notification.setCreatedAt(Instant.now());
        notifications.saveGenerated(notification);
    }
}
