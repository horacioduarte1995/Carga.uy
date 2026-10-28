package uy.carga.business;

import jakarta.annotation.Resource;
import jakarta.ejb.EJB;
import jakarta.ejb.EJBException;
import jakarta.ejb.SessionContext;
import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.persistence.OptimisticLockException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import uy.carga.business.dto.CaseDetail;
import uy.carga.business.dto.CaseSummary;
import uy.carga.domain.AuditAction;
import uy.carga.domain.InspectionAudit;
import uy.carga.domain.InspectionCase;
import uy.carga.domain.ResolutionDecision;
import uy.carga.domain.Defense;
import uy.carga.domain.InspectionCaseStatus;
import uy.carga.domain.CaseNotificationDate;
import uy.carga.domain.InspectionException;
import uy.carga.domain.TransitionHistory;
import uy.carga.domain.DefenseDeadline;
import uy.carga.domain.InspectionTexts;
import uy.carga.domain.CaseTransition;
import uy.carga.persistence.InspectionAuditDaoLocal;
import uy.carga.persistence.InspectionCaseDaoLocal;
import uy.carga.persistence.DefenseDaoLocal;
import uy.carga.persistence.TransitionHistoryDaoLocal;
import uy.carga.persistence.InspectionParameterDaoLocal;

@Stateless
@TransactionAttribute(TransactionAttributeType.REQUIRED)
public class InspectionServiceBean implements InspectionServiceLocal {

    @Resource
    private SessionContext sessionContext;

    @EJB
    private InspectionCaseDaoLocal caseDao;

    @EJB
    private DefenseDaoLocal defenseDao;

    @EJB
    private TransitionHistoryDaoLocal historyDao;

    @EJB
    private InspectionAuditDaoLocal auditDao;

    @EJB
    private InspectionParameterDaoLocal parameterDao;

    @Override
    public CaseDetail registerDefense(Actor actor, Long caseId, String text) throws InspectionException {
        InspectionAuthorization.citizen(actor);
        InspectionCase inspectionCase = findRequired(caseId);
        InspectionAuthorization.sameCompany(actor, companyId(inspectionCase));
        String normalizado = InspectionTexts.defense(text);
        InspectionCaseStatus anterior = inspectionCase.getStatus();
        InspectionCaseStatus nuevo = CaseTransition.transition(
                anterior, InspectionCaseStatus.EN_DESCARGO, isDeadlineOpen(inspectionCase));
        if (defenseDao.findByCase(inspectionCase.getId()) != null) {
            throw InspectionException.invalidStatus();
        }
        inspectionCase.setStatus(nuevo);
        Defense defense = new Defense();
        defense.setInspectionCase(inspectionCase);
        defense.setText(normalizado);
        save(defense, inspectionCase, anterior, nuevo, actor, AuditAction.PRESENTAR_DESCARGO, normalizado);
        return toDetail(inspectionCase, normalizado, null);
    }

    @Override
    public List<CaseSummary> listMyCases(Actor actor) throws InspectionException {
        InspectionAuthorization.citizen(actor);
        if (actor.getCompanyId() == null) {
            throw InspectionException.unauthorized();
        }
        return caseDao.listByCompany(actor.getCompanyId()).stream().map(this::toSummary).toList();
    }

    @Override
    public CaseDetail getMyCase(Actor actor, Long caseId) throws InspectionException {
        InspectionAuthorization.citizen(actor);
        InspectionCase inspectionCase = findRequired(caseId);
        InspectionAuthorization.sameCompany(actor, companyId(inspectionCase));
        return toDetail(inspectionCase);
    }

    @Override
    public List<CaseSummary> getInbox(Actor actor) throws InspectionException {
        InspectionAuthorization.official(actor);
        List<InspectionCase> candidatos = caseDao.listByStatuses(
                List.of(InspectionCaseStatus.NOTIFICADA, InspectionCaseStatus.EN_DESCARGO));
        return InspectionInbox.select(candidatos, deadlineDays(), LocalDate.now()).stream()
                .map(this::toSummary)
                .toList();
    }

    @Override
    public CaseDetail getCase(Actor actor, Long caseId) throws InspectionException {
        InspectionAuthorization.official(actor);
        return toDetail(findRequired(caseId));
    }

    @Override
    public CaseDetail resolveCase(
            Actor actor, Long caseId, ResolutionDecision decision, String grounds, Long version)
            throws InspectionException {
        InspectionAuthorization.official(actor);
        if (decision == null) {
            throw InspectionException.invalidData("La decisión es obligatoria.");
        }
        String normalizado = InspectionTexts.grounds(grounds);
        if (version == null) {
            throw InspectionException.invalidData("La versión es obligatoria.");
        }
        InspectionCase inspectionCase = findRequired(caseId);
        CaseVersion.require(version, inspectionCase.getVersion());
        InspectionCaseStatus anterior = inspectionCase.getStatus();
        InspectionCaseStatus nuevo = CaseTransition.transition(
                anterior, decision.targetStatus(), isDeadlineOpen(inspectionCase));
        inspectionCase.setStatus(nuevo);
        save(null, inspectionCase, anterior, nuevo, actor, AuditAction.RESOLVER, normalizado);
        return toDetail(inspectionCase);
    }

    private void save(
            Defense defense,
            InspectionCase inspectionCase,
            InspectionCaseStatus anterior,
            InspectionCaseStatus nuevo,
            Actor actor,
            AuditAction action,
            String grounds) throws InspectionException {
        Instant ahora = Instant.now();
        TransitionHistory history = new TransitionHistory();
        history.setInspectionCase(inspectionCase);
        history.setPreviousStatus(anterior);
        history.setNewStatus(nuevo);
        history.setOccurredAt(ahora);
        history.setActor(actor.getUserId());
        InspectionAudit audit = new InspectionAudit();
        audit.setInspectionCase(inspectionCase);
        audit.setUsername(actor.getUserId());
        audit.setAction(action);
        audit.setGrounds(grounds);
        audit.setOccurredAt(ahora);
        audit.setPreviousStatus(anterior);
        audit.setNewStatus(nuevo);
        try {
            if (defense != null) {
                defenseDao.save(defense);
            }
            historyDao.save(history);
            auditDao.save(audit);
        } catch (OptimisticLockException ex) {
            throw raiseVersionConflict();
        } catch (EJBException ex) {
            if (isConflict(ex)) {
                throw raiseVersionConflict();
            }
            throw ex;
        }
    }

    private InspectionException raiseVersionConflict() {
        sessionContext.setRollbackOnly();
        return InspectionException.versionConflict();
    }

    private static boolean isConflict(Throwable error) {
        Throwable current = error;
        while (current != null) {
            if (current instanceof OptimisticLockException) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private boolean isDeadlineOpen(InspectionCase inspectionCase) {
        if (inspectionCase.getStatus() != InspectionCaseStatus.NOTIFICADA) {
            return false;
        }
        LocalDate fecha = CaseNotificationDate.from(inspectionCase);
        if (fecha == null) {
            throw new IllegalStateException("El caso notificado no tiene fecha de notificación.");
        }
        return DefenseDeadline.isOpen(fecha, deadlineDays(), LocalDate.now());
    }

    private int deadlineDays() {
        Integer dias = parameterDao.defenseDeadlineDays();
        if (dias == null) {
            throw new IllegalStateException("Falta el parámetro de plazo de descargo.");
        }
        return dias;
    }

    private InspectionCase findRequired(Long caseId) throws InspectionException {
        if (caseId == null) {
            throw InspectionException.caseNotFound();
        }
        InspectionCase inspectionCase = caseDao.find(caseId);
        if (inspectionCase == null) {
            throw InspectionException.caseNotFound();
        }
        return inspectionCase;
    }

    private CaseDetail toDetail(InspectionCase inspectionCase) {
        Defense defense = defenseDao.findByCase(inspectionCase.getId());
        return toDetail(inspectionCase, defense == null ? null : defense.getText(), resolutionGrounds(inspectionCase));
    }

    /** Fundamento de la última resolución del funcionario, o null si el caso aún no fue resuelto. */
    private String resolutionGrounds(InspectionCase inspectionCase) {
        if (inspectionCase.getStatus() != InspectionCaseStatus.CONFIRMADA
                && inspectionCase.getStatus() != InspectionCaseStatus.DESESTIMADA) {
            return null;
        }
        String grounds = null;
        for (InspectionAudit audit : auditDao.listByCase(inspectionCase.getId())) {
            if (audit.getAction() == AuditAction.RESOLVER) {
                grounds = audit.getGrounds();
            }
        }
        return grounds;
    }

    private CaseDetail toDetail(InspectionCase inspectionCase, String defenseText, String grounds) {
        return new CaseDetail(
                inspectionCase.getId(),
                inspectionCase.getType(),
                inspectionCase.getStatus(),
                inspectionCase.getVersion(),
                companyId(inspectionCase),
                vehicleId(inspectionCase),
                CaseNotificationDate.from(inspectionCase),
                inspectionCase.getEvidence(),
                defenseText,
                grounds);
    }

    private CaseSummary toSummary(InspectionCase inspectionCase) {
        return new CaseSummary(
                inspectionCase.getId(),
                inspectionCase.getType(),
                inspectionCase.getStatus(),
                inspectionCase.getVersion(),
                companyId(inspectionCase),
                vehicleId(inspectionCase),
                CaseNotificationDate.from(inspectionCase));
    }

    private static Long companyId(InspectionCase inspectionCase) {
        return inspectionCase.getCompany() == null ? null : inspectionCase.getCompany().getId();
    }

    private static Long vehicleId(InspectionCase inspectionCase) {
        return inspectionCase.getVehicle() == null ? null : inspectionCase.getVehicle().getId();
    }
}
