package uy.carga.it;

import jakarta.ejb.EJB;
import jakarta.ejb.EJBException;
import java.io.File;
import java.time.LocalDate;
import java.util.List;
import org.jboss.arquillian.container.test.api.Deployment;
import org.jboss.arquillian.junit5.ArquillianExtension;
import org.jboss.shrinkwrap.api.ShrinkWrap;
import org.jboss.shrinkwrap.api.importer.ZipImporter;
import org.jboss.shrinkwrap.api.spec.JavaArchive;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import uy.carga.business.Actor;
import uy.carga.business.InspectionServiceLocal;
import uy.carga.business.dto.CaseDetail;
import uy.carga.domain.AuditAction;
import uy.carga.domain.InspectionAudit;
import uy.carga.domain.InspectionErrorCode;
import uy.carga.domain.ResolutionDecision;
import uy.carga.domain.InspectionCaseStatus;
import uy.carga.domain.InspectionException;
import uy.carga.domain.TransitionHistory;
import uy.carga.domain.UserRole;
import uy.carga.domain.ViolationType;
import uy.carga.persistence.InspectionAuditDaoLocal;
import uy.carga.persistence.TransitionHistoryDaoLocal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Corre en WildFly con el datasource CargaDS.
 * {@code mvn verify -Parq-remote} o {@code -Parq-managed}, desde {@code central/}.
 * Sin uno de esos perfiles el adaptador no está en el classpath y failsafe no la ejecuta.
 */
@ExtendWith(ArquillianExtension.class)
class InspectionServiceIT {

    private static final String USUARIO_FUNCIONARIO = "funcionario-it";
    private static final String USUARIO_CIUDADANO = "ciudadano-it";

    @EJB
    private InspectionServiceLocal inspection;

    @EJB
    private InspectionFixture fixture;

    @EJB
    private InspectionAuditDaoLocal auditDao;

    @EJB
    private TransitionHistoryDaoLocal historyDao;

    @Deployment
    static JavaArchive despliegue() {
        File jar = new File("target/central-ejb.jar");
        if (!jar.isFile()) {
            throw new IllegalStateException("No está " + jar.getAbsolutePath());
        }
        return ShrinkWrap.create(ZipImporter.class, "central-ejb.jar")
                .importFrom(jar)
                .as(JavaArchive.class)
                .addPackage(InspectionServiceIT.class.getPackage());
    }

    @BeforeEach
    void plazoDeDiezDias() {
        fixture.plazo(10);
    }

    @Test
    void funcionarioResuelveYCiudadanoOChoferNo() throws InspectionException {
        BuiltCase inspectionCase = inDefense();
        CaseDetail resuelto = inspection.resolveCase(
                official(), inspectionCase.id(), ResolutionDecision.CONFIRMAR, InspectionFixture.FUNDAMENTO, inspectionCase.version());
        assertEquals(InspectionCaseStatus.CONFIRMADA, resuelto.getStatus());

        BuiltCase otro = inDefense();
        assertEquals(InspectionErrorCode.NO_AUTORIZADO, code(() -> inspection.resolveCase(
                new Actor(USUARIO_CIUDADANO, UserRole.CITIZEN, otro.companyId()),
                otro.id(), ResolutionDecision.CONFIRMAR, InspectionFixture.FUNDAMENTO, otro.version())));
        assertEquals(InspectionErrorCode.NO_AUTORIZADO, code(() -> inspection.resolveCase(
                new Actor("chofer-it", UserRole.DRIVER, otro.companyId()),
                otro.id(), ResolutionDecision.DESESTIMAR, InspectionFixture.FUNDAMENTO, otro.version())));
        assertEquals(InspectionCaseStatus.EN_DESCARGO, fixture.status(otro.id()));
    }

    @Test
    void elCiudadanoDeLaEmpresaDueñaDescargaYElDeOtraEmpresaNo() throws InspectionException {
        BuiltCase inspectionCase = notified(LocalDate.now());
        Actor dueno = new Actor(USUARIO_CIUDADANO, UserRole.CITIZEN, inspectionCase.companyId());
        CaseDetail defense = inspection.registerDefense(dueno, inspectionCase.id(), InspectionFixture.DEFENSE);
        assertEquals(InspectionCaseStatus.EN_DESCARGO, defense.getStatus());
        assertEquals(InspectionFixture.DEFENSE, defense.getDefense());

        BuiltCase ajeno = notified(LocalDate.now());
        Long otraEmpresa = fixture.company();
        assertEquals(InspectionErrorCode.NO_AUTORIZADO, code(() -> inspection.registerDefense(
                new Actor("ciudadano-ajeno", UserRole.CITIZEN, otraEmpresa),
                ajeno.id(), InspectionFixture.DEFENSE)));
        assertEquals(InspectionCaseStatus.NOTIFICADA, fixture.status(ajeno.id()));
    }

    @Test
    void elChoferDeLaEmpresaDueñaNoPresentaDescargo() {
        BuiltCase inspectionCase = notified(LocalDate.now());
        assertEquals(InspectionErrorCode.NO_AUTORIZADO, code(() -> inspection.registerDefense(
                new Actor("chofer-dueno", UserRole.DRIVER, inspectionCase.companyId()),
                inspectionCase.id(), InspectionFixture.DEFENSE)));
        assertEquals(InspectionCaseStatus.NOTIFICADA, fixture.status(inspectionCase.id()));
    }

    @Test
    void sinActorRespondeNoAutenticado() {
        BuiltCase inspectionCase = notified(LocalDate.now());
        assertEquals(InspectionErrorCode.NO_AUTENTICADO,
                code(() -> inspection.registerDefense(null, inspectionCase.id(), InspectionFixture.DEFENSE)));
        assertEquals(InspectionErrorCode.NO_AUTENTICADO,
                code(() -> inspection.resolveCase(
                        null, inspectionCase.id(), ResolutionDecision.CONFIRMAR, InspectionFixture.FUNDAMENTO, inspectionCase.version())));
    }

    @Test
    void fundamentoVacioNoCambiaElCasoNiAudita() {
        BuiltCase inspectionCase = inDefense();
        assertEquals(InspectionErrorCode.DATO_INVALIDO, code(() -> inspection.resolveCase(
                official(), inspectionCase.id(), ResolutionDecision.CONFIRMAR, "   ", inspectionCase.version())));
        assertEquals(InspectionCaseStatus.EN_DESCARGO, fixture.status(inspectionCase.id()));
        assertTrue(auditDao.listByCase(inspectionCase.id()).isEmpty());
        assertTrue(historyDao.listByCase(inspectionCase.id()).isEmpty());
    }

    @Test
    void resolverDosVecesNoAgregaOtraAuditoria() throws InspectionException {
        BuiltCase inspectionCase = inDefense();
        CaseDetail resuelto = inspection.resolveCase(
                official(), inspectionCase.id(), ResolutionDecision.CONFIRMAR, InspectionFixture.FUNDAMENTO, inspectionCase.version());
        assertEquals(InspectionErrorCode.ESTADO_INVALIDO, code(() -> inspection.resolveCase(
                official(), inspectionCase.id(), ResolutionDecision.DESESTIMAR, InspectionFixture.FUNDAMENTO, resuelto.getVersion())));
        assertEquals(1, auditDao.listByCase(inspectionCase.id()).size());
        assertEquals(1, historyDao.listByCase(inspectionCase.id()).size());
        assertEquals(InspectionCaseStatus.CONFIRMADA, fixture.status(inspectionCase.id()));
    }

    @Test
    void dosResolucionesALaVezDejanUnaSolaAuditoria() {
        BuiltCase inspectionCase = inDefense();
        List<String> resultados = fixture.resolveConcurrently(official(), inspectionCase.id(), inspectionCase.version());
        assertEquals(1, resultados.stream().filter("OK"::equals).count(), resultados.toString());
        assertEquals(1, resultados.stream().filter(InspectionErrorCode.CONFLICTO_VERSION.name()::equals).count(),
                resultados.toString());
        assertEquals(InspectionCaseStatus.CONFIRMADA, fixture.status(inspectionCase.id()));
        assertEquals(1, auditDao.listByCase(inspectionCase.id()).size());
        assertEquals(1, historyDao.listByCase(inspectionCase.id()).size());
    }

    @Test
    void siFallaLaAuditoriaElEstadoNoCambia() {
        BuiltCase inspectionCase = inDefense();
        fixture.rejectAuditInserts();
        try {
            assertThrows(EJBException.class, () -> inspection.resolveCase(
                    official(), inspectionCase.id(), ResolutionDecision.CONFIRMAR, InspectionFixture.FUNDAMENTO, inspectionCase.version()));
            assertEquals(InspectionCaseStatus.EN_DESCARGO, fixture.status(inspectionCase.id()));
            assertTrue(auditDao.listByCase(inspectionCase.id()).isEmpty());
            assertTrue(historyDao.listByCase(inspectionCase.id()).isEmpty());
        } finally {
            fixture.allowAuditInserts();
        }
    }

    @Test
    void laAuditoriaYElHistorialGuardanQuienCuandoYLosEstados() throws InspectionException {
        BuiltCase inspectionCase = notified(LocalDate.now());
        inspection.registerDefense(
                new Actor(USUARIO_CIUDADANO, UserRole.CITIZEN, inspectionCase.companyId()),
                inspectionCase.id(),
                "  " + InspectionFixture.DEFENSE + "  ");

        List<InspectionAudit> auditorias = auditDao.listByCase(inspectionCase.id());
        assertEquals(1, auditorias.size());
        InspectionAudit audit = auditorias.get(0);
        assertEquals(USUARIO_CIUDADANO, audit.getUsername());
        assertEquals(AuditAction.PRESENTAR_DESCARGO, audit.getAction());
        assertEquals(InspectionFixture.DEFENSE, audit.getGrounds());
        assertNotNull(audit.getOccurredAt());
        assertEquals(inspectionCase.id(), audit.getInspectionCase().getId());
        assertEquals(InspectionCaseStatus.NOTIFICADA, audit.getPreviousStatus());
        assertEquals(InspectionCaseStatus.EN_DESCARGO, audit.getNewStatus());

        List<TransitionHistory> history = historyDao.listByCase(inspectionCase.id());
        assertEquals(1, history.size());
        assertEquals(USUARIO_CIUDADANO, history.get(0).getActor());
        assertNotNull(history.get(0).getOccurredAt());
        assertEquals(InspectionCaseStatus.NOTIFICADA, history.get(0).getPreviousStatus());
        assertEquals(InspectionCaseStatus.EN_DESCARGO, history.get(0).getNewStatus());
    }

    @Test
    void elTriggerRechazaUpdateYDeleteDeAuditoria() throws InspectionException {
        BuiltCase inspectionCase = inDefense();
        inspection.resolveCase(
                official(), inspectionCase.id(), ResolutionDecision.DESESTIMAR, InspectionFixture.FUNDAMENTO, inspectionCase.version());
        Long auditId = auditDao.listByCase(inspectionCase.id()).get(0).getId();

        assertThrows(EJBException.class, () -> fixture.updateAudit(auditId));
        assertThrows(EJBException.class, () -> fixture.deleteAudit(auditId));

        List<InspectionAudit> auditorias = auditDao.listByCase(inspectionCase.id());
        assertEquals(1, auditorias.size());
        assertEquals(InspectionFixture.FUNDAMENTO, auditorias.get(0).getGrounds());
    }

    @Test
    void notificadaConPlazoVencidoSeResuelveYConPlazoVigenteNo() throws InspectionException {
        BuiltCase isExpired = notified(LocalDate.now().minusDays(11));
        CaseDetail resuelto = inspection.resolveCase(
                official(), isExpired.id(), ResolutionDecision.DESESTIMAR, InspectionFixture.FUNDAMENTO, isExpired.version());
        assertEquals(InspectionCaseStatus.DESESTIMADA, resuelto.getStatus());
        assertEquals(AuditAction.RESOLVER, auditDao.listByCase(isExpired.id()).get(0).getAction());

        BuiltCase isOpen = notified(LocalDate.now());
        assertEquals(InspectionErrorCode.PLAZO_VIGENTE, code(() -> inspection.resolveCase(
                official(), isOpen.id(), ResolutionDecision.CONFIRMAR, InspectionFixture.FUNDAMENTO, isOpen.version())));
        assertEquals(InspectionCaseStatus.NOTIFICADA, fixture.status(isOpen.id()));
        assertTrue(auditDao.listByCase(isOpen.id()).isEmpty());
    }

    private BuiltCase inDefense() {
        return fixture.newCase(
                InspectionCaseStatus.EN_DESCARGO, ViolationType.DESVIO_DE_RUTA, LocalDate.now().minusDays(1));
    }

    private BuiltCase notified(LocalDate fecha) {
        return fixture.newCase(InspectionCaseStatus.NOTIFICADA, ViolationType.EXCESO_CARGA, fecha);
    }

    private static Actor official() {
        return new Actor(USUARIO_FUNCIONARIO, UserRole.OFFICIAL, null);
    }

    private static InspectionErrorCode code(Action action) {
        return assertThrows(InspectionException.class, action::execute).getCode();
    }

    @FunctionalInterface
    private interface Action {
        void execute() throws InspectionException;
    }
}
