package uy.carga.business;

import jakarta.ejb.Local;
import java.util.List;
import uy.carga.business.dto.CompanyNotificationView;
import uy.carga.business.dto.UnreadNotifications;
import uy.carga.domain.InspectionException;

@Local
public interface CompanyNotificationServiceLocal {

    List<CompanyNotificationView> list(Actor actor) throws InspectionException;

    UnreadNotifications unread(Actor actor) throws InspectionException;

    CompanyNotificationView markRead(Actor actor, Long id) throws InspectionException;
}
