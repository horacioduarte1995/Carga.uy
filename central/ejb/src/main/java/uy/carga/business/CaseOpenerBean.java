package uy.carga.business;

import jakarta.ejb.EJB;
import jakarta.ejb.Local;
import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.jboss.logging.Logger;
import org.jboss.logging.MDC;
import uy.carga.business.detection.CaseOpener;
import uy.carga.business.detection.CompanyNotifier;
import uy.carga.business.detection.Detection;
import uy.carga.business.detection.ExcessWeightRule;
import uy.carga.business.detection.Fact;
import uy.carga.business.detection.NoWaybillRule;
import uy.carga.business.detection.RouteDeviationRule;
import uy.carga.business.detection.UnauthorizedVehicleRule;
import uy.carga.domain.Company;
import uy.carga.domain.InspectionCase;
import uy.carga.domain.InspectionCaseStatus;
import uy.carga.domain.TransitionHistory;
import uy.carga.domain.Vehicle;
import uy.carga.domain.ViolationType;
import uy.carga.domain.Waybill;
import uy.carga.persistence.TransitionHistoryDaoLocal;
import uy.carga.persistence.WaybillFinder;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/**
 * Abre y notifica los casos que detecta el motor (CUC-02, pasos 5 y 6; createCaseIfAbsent,
 * notifyCarrier y markAsNotified en la secuencia del SAD).
 *
 * - Sin duplicados (AD-03): si ya hay un caso con la clave de la detección, no se abre otro.
 *   Si ese caso quedó detectado porque el aviso falló, se vuelve a avisar; si ya se notificó, no
 *   se repite el aviso (flujo alternativo 3a).
 * - Cada caso va en su propia transacción (REQUIRES_NEW): si dos hilos abren el mismo caso a la
 *   vez, el índice único hace fallar solo a uno, y no se pierden las otras infracciones del
 *   mismo hecho.
 * - La transición detectada → notificada la hace la plataforma, no un usuario: CaseTransition de
 *   CU_03 no la habilita, y queda en el historial con el actor "sistema".
 */
@Stateless
@Local(CaseOpener.class)
public class CaseOpenerBean implements CaseOpener {

    private static final Logger LOG = Logger.getLogger(CaseOpenerBean.class);

    private static final ZoneId URUGUAY = ZoneId.of("America/Montevideo");

    static final String ACTOR = "sistema";

    private static final String[] MDC_KEYS = {"detectionKey", "caseId"};

    @PersistenceContext(unitName = "centralPersistenceUnit")
    private EntityManager em;

    @EJB
    private TransitionHistoryDaoLocal historyDao;

    @Inject
    private CompanyNotifier notifier;

    @Inject
    private WaybillFinder waybillFinder;

    @Override
    @TransactionAttribute(TransactionAttributeType.REQUIRES_NEW)
    public void open(Detection detection, Fact fact, Vehicle vehicle) {
        try {
            MDC.put("detectionKey", detection.key().value());
            InspectionCase inspectionCase = findByKey(detection.key().value());
            if (inspectionCase == null) {
                // Referencias y no las entidades que llegan: vienen de otra transacción
                Long waybillId = waybillIdFor(detection, fact, waybillFinder);
                inspectionCase = newCase(detection, fact, em.getReference(Vehicle.class, vehicle.getId()),
                        em.getReference(Company.class, vehicle.getCompany().getId()),
                        waybillId == null ? null : em.getReference(Waybill.class, waybillId));
                em.persist(inspectionCase);
                MDC.put("caseId", String.valueOf(inspectionCase.getId()));
                LOG.info("inspection case detected");
            } else if (inspectionCase.getStatus() != InspectionCaseStatus.DETECTADA) {
                return;
            }
            notifyCompany(inspectionCase);
        } finally {
            for (String key : MDC_KEYS) {
                MDC.remove(key);
            }
        }
    }

    private void notifyCompany(InspectionCase inspectionCase) {
        // Si el aviso lanza, no se relanza: el caso sigue DETECTADA, sin notificationDate, y el
        // resto de las infracciones del mismo hecho no se pierde. El mismo hecho se vuelve a avisar
        // al reprocesarlo. El caso pasa a NOTIFICADA solo cuando el aviso se guardó.
        RuntimeException failure = notificationFailure(notifier, inspectionCase);
        if (failure != null) {
            LOG.warn("company notification failed: the case stays detected", failure);
            return;
        }
        historyDao.save(markNotified(inspectionCase, LocalDate.now(URUGUAY), Instant.now()));
    }

    static RuntimeException notificationFailure(CompanyNotifier notifier, InspectionCase inspectionCase) {
        try {
            notifier.notifyCompany(inspectionCase);
            return null;
        } catch (RuntimeException ex) {
            return ex;
        }
    }

    private InspectionCase findByKey(String detectionKey) {
        List<InspectionCase> found = em.createQuery(
                        "select c from InspectionCase c where c.detectionKey = :detectionKey", InspectionCase.class)
                .setParameter("detectionKey", detectionKey)
                .getResultList();
        return found.isEmpty() ? null : found.get(0);
    }

    // La Guía del caso. Desvío de ruta la trae la detección. Exceso de carga y habilitación la buscan
    // por vehículo y día, y sin una sola Guía quedan en null. Viaje sin guía no tiene.
    static Long waybillIdFor(Detection detection, Fact fact, WaybillFinder waybillFinder) {
        return switch (detection.rule()) {
            case RouteDeviationRule.RULE -> detection.waybillId();
            case ExcessWeightRule.RULE, UnauthorizedVehicleRule.RULE ->
                    waybillFinder.findWaybillAt(fact.licensePlate(), fact.measuredAt()).orElse(null);
            default -> null;
        };
    }

    static InspectionCase newCase(Detection detection, Fact fact, Vehicle vehicle, Company company, Waybill waybill) {
        InspectionCase inspectionCase = new InspectionCase();
        inspectionCase.setWaybill(waybill);
        inspectionCase.setType(violationType(detection.rule()));
        inspectionCase.setStatus(InspectionCaseStatus.DETECTADA);
        inspectionCase.setVehicle(vehicle);
        inspectionCase.setCompany(company);
        inspectionCase.setDetectionKey(detection.key().value());
        inspectionCase.setEvidence(detection.summary());
        inspectionCase.setDetectedAt(fact.measuredAt());
        return inspectionCase;
    }

    // Pasa el caso a notificada y devuelve la transición para el historial. La fecha arranca el
    // plazo del descargo de CU_03
    static TransitionHistory markNotified(InspectionCase inspectionCase, LocalDate today, Instant now) {
        InspectionCaseStatus previous = inspectionCase.getStatus();
        inspectionCase.setStatus(InspectionCaseStatus.NOTIFICADA);
        inspectionCase.setNotificationDate(today);
        TransitionHistory history = new TransitionHistory();
        history.setInspectionCase(inspectionCase);
        history.setPreviousStatus(previous);
        history.setNewStatus(InspectionCaseStatus.NOTIFICADA);
        history.setOccurredAt(now);
        history.setActor(ACTOR);
        return history;
    }

    // Las reglas se nombran en inglés, como el código; el caso usa los nombres de la letra
    static ViolationType violationType(String rule) {
        return switch (rule) {
            case UnauthorizedVehicleRule.RULE -> ViolationType.VEHICULO_SIN_HABILITACION;
            case ExcessWeightRule.RULE -> ViolationType.EXCESO_CARGA;
            case NoWaybillRule.RULE -> ViolationType.VIAJE_SIN_GUIA;
            case RouteDeviationRule.RULE -> ViolationType.DESVIO_DE_RUTA;
            default -> throw new IllegalArgumentException("Regla sin tipo de infracción: " + rule);
        };
    }
}
