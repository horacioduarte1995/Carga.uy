package uy.carga.persistence;

import jakarta.ejb.Local;
import java.util.List;
import uy.carga.domain.CompanyNotification;
import uy.carga.domain.CompanyNotificationType;

@Local
public interface CompanyNotificationDaoLocal {

    /** Si ya hay un aviso de ese caso y tipo, no inserta otro. */
    void saveGenerated(CompanyNotification notification);

    /** Al resolver. Si no se puede guardar, la excepción sale y la resolución no se confirma. */
    void saveResolution(CompanyNotification notification);

    CompanyNotification find(Long id);

    CompanyNotification findByCaseAndType(Long caseId, CompanyNotificationType type);

    List<CompanyNotification> listByCompany(Long companyId);

    long countUnread(Long companyId);

    void flush(CompanyNotification notification);
}
