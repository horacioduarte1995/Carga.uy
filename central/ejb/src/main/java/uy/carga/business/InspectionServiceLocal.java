package uy.carga.business;

import jakarta.ejb.Local;
import java.util.List;
import uy.carga.business.dto.CaseDetail;
import uy.carga.business.dto.CaseSummary;
import uy.carga.domain.ResolutionDecision;
import uy.carga.domain.InspectionException;

/**
 * Caso de uso de fiscalización. Solo local: el {@link Actor} lo arma la capa web.
 */
@Local
public interface InspectionServiceLocal {

    CaseDetail registerDefense(Actor actor, Long caseId, String text) throws InspectionException;

    List<CaseSummary> listMyCases(Actor actor) throws InspectionException;

    CaseDetail getMyCase(Actor actor, Long caseId) throws InspectionException;

    List<CaseSummary> getInbox(Actor actor) throws InspectionException;

    CaseDetail getCase(Actor actor, Long caseId) throws InspectionException;

    CaseDetail resolveCase(Actor actor, Long caseId, ResolutionDecision decision, String grounds, Long version)
            throws InspectionException;
}
