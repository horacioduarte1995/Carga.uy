package uy.carga.business;

import jakarta.ejb.Local;
import java.util.List;
import uy.carga.business.dto.CaseDetail;
import uy.carga.business.dto.CaseSummary;
import uy.carga.business.dto.InboxPage;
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

    /**
     * Bandeja o resueltos, filtrado en la base. Sin criterio es la bandeja completa.
     * Una empresa que no existe es un dato inválido.
     */
    InboxPage getInbox(Actor actor, InboxCriteria criteria) throws InspectionException;

    CaseDetail getCase(Actor actor, Long caseId) throws InspectionException;

    CaseDetail resolveCase(Actor actor, Long caseId, ResolutionDecision decision, String grounds, Long version)
            throws InspectionException;
}
