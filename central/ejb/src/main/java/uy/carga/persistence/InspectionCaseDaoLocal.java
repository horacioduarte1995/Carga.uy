package uy.carga.persistence;

import jakarta.ejb.Local;
import java.util.List;
import uy.carga.domain.InspectionCase;
import uy.carga.domain.InspectionCaseStatus;

@Local
public interface InspectionCaseDaoLocal {

    InspectionCase find(Long id);

    List<InspectionCase> listByCompany(Long companyId);

    List<InspectionCase> listByStatuses(List<InspectionCaseStatus> statuses);
}
