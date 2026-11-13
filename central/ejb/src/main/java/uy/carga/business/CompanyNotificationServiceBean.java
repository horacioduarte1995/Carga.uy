package uy.carga.business;

import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import java.time.Instant;
import java.util.List;
import uy.carga.business.dto.CompanyNotificationView;
import uy.carga.business.dto.UnreadNotifications;
import uy.carga.domain.CompanyNotification;
import uy.carga.domain.InspectionException;
import uy.carga.persistence.CompanyNotificationDaoLocal;

/**
 * Bandeja de la empresa. Solo un ciudadano ve las notificaciones de su empresa.
 */
@Stateless
public class CompanyNotificationServiceBean implements CompanyNotificationServiceLocal {

    @EJB
    private CompanyNotificationDaoLocal notifications;

    @Override
    public List<CompanyNotificationView> list(Actor actor) throws InspectionException {
        Long companyId = companyOf(actor);
        return notifications.listByCompany(companyId).stream().map(CompanyNotificationServiceBean::toView).toList();
    }

    @Override
    public UnreadNotifications unread(Actor actor) throws InspectionException {
        return new UnreadNotifications(notifications.countUnread(companyOf(actor)));
    }

    @Override
    public CompanyNotificationView markRead(Actor actor, Long id) throws InspectionException {
        Long companyId = companyOf(actor);
        CompanyNotification notification = notifications.find(id);
        Long owner = notification == null || notification.getCompany() == null
                ? null
                : notification.getCompany().getId();
        if (owner == null || !owner.equals(companyId)) {
            throw InspectionException.unauthorized();
        }
        if (notification.getReadAt() == null) {
            notification.setReadAt(Instant.now());
            notifications.flush(notification);
        }
        return toView(notification);
    }

    private static Long companyOf(Actor actor) throws InspectionException {
        InspectionAuthorization.citizen(actor);
        if (actor.getCompanyId() == null) {
            throw InspectionException.unauthorized();
        }
        return actor.getCompanyId();
    }

    private static CompanyNotificationView toView(CompanyNotification notification) {
        return new CompanyNotificationView(
                notification.getId(),
                notification.getInspectionCase().getId(),
                notification.getType(),
                notification.getMessage(),
                notification.getCreatedAt(),
                notification.getReadAt());
    }
}
