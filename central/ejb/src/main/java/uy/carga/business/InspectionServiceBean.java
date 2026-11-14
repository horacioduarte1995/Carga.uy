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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import uy.carga.business.dto.CaseDetail;
import uy.carga.business.dto.CaseSummary;
import uy.carga.business.dto.InboxPage;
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
import uy.carga.domain.Company;
import uy.carga.domain.CompanyNotification;
import uy.carga.domain.CompanyNotificationType;
import uy.carga.domain.Vehicle;
import uy.carga.domain.Waybill;
import uy.carga.persistence.CatalogDaoLocal;
import uy.carga.persistence.CompanyNotificationDaoLocal;
import uy.carga.persistence.InspectionAuditDaoLocal;
import uy.carga.persistence.InspectionCaseDaoLocal;
import uy.carga.persistence.DefenseDaoLocal;
import uy.carga.persistence.ResolutionStamp;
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

    @EJB
    private CatalogDaoLocal catalog;

    @EJB
    private CompanyNotificationDaoLocal notificationDao;

    public static final String EMPRESA_INEXISTENTE = "La empresa no existe.";
    public static final String ESTADO_DE_OTRA_PESTANA = "El estado no corresponde a esta pestaña.";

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
        return toDetail(inspectionCase, normalizado, null, null, null, loadDeadline());
    }

    @Override
    public List<CaseSummary> listMyCases(Actor actor) throws InspectionException {
        InspectionAuthorization.citizen(actor);
        if (actor.getCompanyId() == null) {
            throw InspectionException.unauthorized();
        }
        Deadline plazo = loadDeadline();
        return caseDao.listByCompany(actor.getCompanyId()).stream()
                .map(inspectionCase -> toSummary(inspectionCase, null, plazo))
                .toList();
    }

    @Override
    public CaseDetail getMyCase(Actor actor, Long caseId) throws InspectionException {
        InspectionAuthorization.citizen(actor);
        InspectionCase inspectionCase = findRequired(caseId);
        InspectionAuthorization.sameCompany(actor, companyId(inspectionCase));
        return toDetail(inspectionCase);
    }

    @Override
    public InboxPage getInbox(Actor actor, InboxCriteria criteria) throws InspectionException {
        InspectionAuthorization.official(actor);
        InboxCriteria pedido = criteria == null ? new InboxCriteria(null, null, null, null) : criteria;
        if (pedido.companyId() != null && catalog.findCompany(pedido.companyId()) == null) {
            throw InspectionException.invalidData(EMPRESA_INEXISTENTE);
        }
        if (pedido.status() != null && !pedido.tab().admits(pedido.status())) {
            throw InspectionException.invalidData(ESTADO_DE_OTRA_PESTANA);
        }
        List<InspectionCaseStatus> listed = pedido.status() == null
                ? pedido.tab().statuses()
                : List.of(pedido.status());
        List<InspectionCase> cases = caseDao.listForInbox(listed, pedido.type(), pedido.companyId());
        Map<Long, ResolutionStamp> resolutions = resolutions(cases);
        long bandeja = caseDao.countForInbox(InboxTab.BANDEJA.statuses(), pedido.type(), pedido.companyId());
        long resueltos = caseDao.countForInbox(InboxTab.RESUELTOS.statuses(), pedido.type(), pedido.companyId());
        Deadline plazo = loadDeadline();
        return new InboxPage(
                cases.stream()
                        .map(inspectionCase -> toSummary(inspectionCase, resolutions.get(inspectionCase.getId()), plazo))
                        .toList(),
                bandeja,
                resueltos);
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
            // Misma transacción que el historial y la auditoría. Si la bandeja falla, esta
            // excepción sale y la resolución no se confirma.
            if (nuevo == InspectionCaseStatus.EN_DESCARGO) {
                notificationDao.saveGenerated(defenseNotice(inspectionCase, grounds, ahora));
            }
            if (nuevo == InspectionCaseStatus.CONFIRMADA || nuevo == InspectionCaseStatus.DESESTIMADA) {
                notificationDao.saveResolution(resolvedNotice(inspectionCase, grounds, ahora));
            }
        } catch (OptimisticLockException ex) {
            throw raiseVersionConflict();
        } catch (EJBException ex) {
            if (isConflict(ex)) {
                throw raiseVersionConflict();
            }
            throw ex;
        }
    }

    private static CompanyNotification defenseNotice(InspectionCase inspectionCase, String text, Instant now) {
        CompanyNotification notification = new CompanyNotification();
        notification.setCompany(inspectionCase.getCompany());
        notification.setInspectionCase(inspectionCase);
        notification.setType(CompanyNotificationType.DESCARGO_PRESENTADO);
        notification.setMessage(CompanyNotificationText.defense(inspectionCase.getType(), text));
        notification.setCreatedAt(now);
        return notification;
    }

    private static CompanyNotification resolvedNotice(InspectionCase inspectionCase, String grounds, Instant now) {
        CompanyNotification notification = new CompanyNotification();
        notification.setCompany(inspectionCase.getCompany());
        notification.setInspectionCase(inspectionCase);
        notification.setType(CompanyNotificationType.CASO_RESUELTO);
        notification.setMessage(CompanyNotificationText.resolved(inspectionCase.getStatus(), grounds));
        notification.setCreatedAt(now);
        return notification;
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
        return toDetail(inspectionCase, loadDeadline());
    }

    private CaseDetail toDetail(InspectionCase inspectionCase, Deadline plazo) {
        Defense defense = defenseDao.findByCase(inspectionCase.getId());
        ResolutionView resolution = resolutionOf(inspectionCase);
        return toDetail(
                inspectionCase,
                defense == null ? null : defense.getText(),
                resolution == null ? null : resolution.grounds(),
                resolution == null ? null : resolution.occurredAt(),
                resolution == null ? null : resolution.username(),
                plazo);
    }

    /** Última acción RESOLVER de la auditoría. No se lee si el caso sigue abierto. */
    private ResolutionView resolutionOf(InspectionCase inspectionCase) {
        if (!inspectionCase.getStatus().isFinal()) {
            return null;
        }
        ResolutionView last = null;
        for (InspectionAudit audit : auditDao.listByCase(inspectionCase.getId())) {
            if (audit.getAction() == AuditAction.RESOLVER) {
                last = new ResolutionView(audit.getGrounds(), audit.getUsername(), audit.getOccurredAt());
            }
        }
        return last;
    }

    private CaseDetail toDetail(
            InspectionCase inspectionCase,
            String defenseText,
            String grounds,
            Instant resolvedAt,
            String resolvedBy,
            Deadline plazo) {
        LocalDate notificacion = CaseNotificationDate.from(inspectionCase);
        return new CaseDetail(
                inspectionCase.getId(),
                inspectionCase.getType(),
                inspectionCase.getStatus(),
                inspectionCase.getVersion(),
                companyId(inspectionCase),
                companyName(inspectionCase),
                vehicleId(inspectionCase),
                licensePlate(inspectionCase),
                notificacion,
                inspectionCase.getEvidence(),
                defenseText,
                grounds,
                resolvedAt,
                resolvedBy,
                waybillId(inspectionCase),
                plazo.until(notificacion),
                plazo.open(inspectionCase.getStatus(), notificacion));
    }

    private CaseSummary toSummary(InspectionCase inspectionCase, ResolutionStamp resolution, Deadline plazo) {
        LocalDate notificacion = CaseNotificationDate.from(inspectionCase);
        return new CaseSummary(
                inspectionCase.getId(),
                inspectionCase.getType(),
                inspectionCase.getStatus(),
                inspectionCase.getVersion(),
                companyId(inspectionCase),
                companyName(inspectionCase),
                vehicleId(inspectionCase),
                licensePlate(inspectionCase),
                notificacion,
                resolution == null ? null : resolution.occurredAt(),
                resolution == null ? null : resolution.username(),
                waybillId(inspectionCase),
                plazo.until(notificacion),
                plazo.open(inspectionCase.getStatus(), notificacion));
    }

    /** Una sola lectura del parámetro para todos los casos de la respuesta. */
    private Deadline loadDeadline() {
        return new Deadline(deadlineDays(), LocalDate.now());
    }

    private record Deadline(int days, LocalDate today) {
        LocalDate until(LocalDate notificationDate) {
            return notificationDate == null ? null : notificationDate.plusDays(days);
        }

        boolean open(InspectionCaseStatus status, LocalDate notificationDate) {
            return status == InspectionCaseStatus.NOTIFICADA
                    && notificationDate != null
                    && DefenseDeadline.isOpen(notificationDate, days, today);
        }
    }

    /** Una consulta para todos los casos resueltos de la página. La más nueva pisa a la anterior. */
    private Map<Long, ResolutionStamp> resolutions(List<InspectionCase> cases) {
        List<Long> ids = cases.stream()
                .filter(inspectionCase -> inspectionCase.getStatus().isFinal())
                .map(InspectionCase::getId)
                .toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        Map<Long, ResolutionStamp> byCase = new HashMap<>();
        for (ResolutionStamp stamp : auditDao.listResolutions(ids)) {
            byCase.put(stamp.caseId(), stamp);
        }
        return byCase;
    }

    private record ResolutionView(String grounds, String username, Instant occurredAt) {
    }

    private static Long companyId(InspectionCase inspectionCase) {
        return inspectionCase.getCompany() == null ? null : inspectionCase.getCompany().getId();
    }

    private static Long vehicleId(InspectionCase inspectionCase) {
        return inspectionCase.getVehicle() == null ? null : inspectionCase.getVehicle().getId();
    }

    private static String companyName(InspectionCase inspectionCase) {
        Company company = inspectionCase.getCompany();
        if (company == null || company.getName() == null || company.getName().isBlank()) {
            return null;
        }
        return company.getName().strip();
    }

    private static String licensePlate(InspectionCase inspectionCase) {
        Vehicle vehicle = inspectionCase.getVehicle();
        if (vehicle == null || vehicle.getLicensePlate() == null || vehicle.getLicensePlate().isBlank()) {
            return null;
        }
        return vehicle.getLicensePlate().strip();
    }

    private static Long waybillId(InspectionCase inspectionCase) {
        Waybill waybill = inspectionCase.getWaybill();
        return waybill == null ? null : waybill.getId();
    }
}
