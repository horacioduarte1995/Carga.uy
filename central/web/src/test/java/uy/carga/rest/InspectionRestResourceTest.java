package uy.carga.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.ws.rs.core.Response;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import uy.carga.business.Actor;
import uy.carga.business.CurrentIdentity;
import uy.carga.business.InboxCriteria;
import uy.carga.business.InboxTab;
import uy.carga.business.InspectionServiceLocal;
import uy.carga.business.dto.CaseDetail;
import uy.carga.business.dto.CaseSummary;
import uy.carga.business.dto.InboxPage;
import uy.carga.domain.InspectionCaseStatus;
import uy.carga.domain.InspectionErrorCode;
import uy.carga.domain.InspectionException;
import uy.carga.domain.ResolutionDecision;
import uy.carga.domain.UserRole;
import uy.carga.domain.ViolationType;

class InspectionRestResourceTest {

    private final RecordingInspection inspection = new RecordingInspection();
    private final FixedIdentity identity = new FixedIdentity(new Actor("dev-funcionario", UserRole.OFFICIAL, null));
    private final InspectionRestResource resource = resource(inspection, identity);

    @Test
    void cadaCodigoSaleConSuHttp() {
        assertEquals(401, InspectionResponse.status(InspectionErrorCode.NO_AUTENTICADO).getStatusCode());
        assertEquals(403, InspectionResponse.status(InspectionErrorCode.NO_AUTORIZADO).getStatusCode());
        assertEquals(404, InspectionResponse.status(InspectionErrorCode.CASO_NO_ENCONTRADO).getStatusCode());
        assertEquals(400, InspectionResponse.status(InspectionErrorCode.DATO_INVALIDO).getStatusCode());
        assertEquals(409, InspectionResponse.status(InspectionErrorCode.PLAZO_VENCIDO).getStatusCode());
        assertEquals(409, InspectionResponse.status(InspectionErrorCode.ESTADO_INVALIDO).getStatusCode());
        assertEquals(409, InspectionResponse.status(InspectionErrorCode.PLAZO_VIGENTE).getStatusCode());
        assertEquals(409, InspectionResponse.status(InspectionErrorCode.CONFLICTO_VERSION).getStatusCode());
    }

    @Test
    void laDecisionSoloAceptaConfirmarODesestimar() throws InspectionException {
        assertEquals(ResolutionDecision.CONFIRMAR, InspectionRestResource.decision(" CONFIRMAR "));
        assertEquals(ResolutionDecision.DESESTIMAR, InspectionRestResource.decision("DESESTIMAR"));
        assertEquals(InspectionErrorCode.DATO_INVALIDO, code(() -> InspectionRestResource.decision(null)));
        assertEquals(InspectionErrorCode.DATO_INVALIDO, code(() -> InspectionRestResource.decision(" ")));
        assertEquals(InspectionErrorCode.DATO_INVALIDO, code(() -> InspectionRestResource.decision("ARCHIVAR")));
    }

    @Test
    void losParametrosVaciosSonLaBandejaSinFiltros() {
        Response response = resource.getInbox(null, " ", "", null);

        assertEquals(200, response.getStatus());
        assertEquals(new InboxCriteria(null, null, null, null), inspection.criteria);
        assertEquals(InboxTab.BANDEJA, inspection.criteria.tab());
        assertEquals(new Actor("dev-funcionario", UserRole.OFFICIAL, null), inspection.actor);
    }

    @Test
    void laPestanaElTipoElEstadoYLaEmpresaLleganAlServicio() {
        resource.getInbox("Resueltos", " EXCESO_CARGA ", "CONFIRMADA", " 8 ");

        assertEquals(new InboxCriteria(
                InboxTab.RESUELTOS, ViolationType.EXCESO_CARGA, InspectionCaseStatus.CONFIRMADA, 8L), inspection.criteria);
    }

    @Test
    void unParametroMalEscritoEs400YElServicioNoSeLlama() {
        assertEquals(400, resource.getInbox("archivo", null, null, null).getStatus());
        assertEquals(400, resource.getInbox(null, "OTRO", null, null).getStatus());
        assertEquals(400, resource.getInbox(null, null, "CERRADA", null).getStatus());
        assertEquals(400, resource.getInbox(null, null, null, "abc").getStatus());
        assertTrue(inspection.calls.isEmpty());
        assertEquals("La pestaña tiene que ser bandeja o resueltos.",
                ((InspectionError) resource.getInbox("archivo", null, null, null).getEntity()).getMensaje());
    }

    @Test
    void sinSesionEs401YElServicioNoSeLlama() {
        identity.actor = null;

        assertEquals(401, resource.getInbox(null, null, null, null).getStatus());
        assertTrue(inspection.calls.isEmpty());
    }

    @Test
    void unRolQueNoEsFuncionarioEs403() {
        inspection.denied = true;

        assertEquals(403, resource.getInbox(null, null, null, null).getStatus());
    }

    @Test
    void unaEmpresaInexistenteQueRechazaElServicioEs400() {
        inspection.invalid = true;

        Response response = resource.getInbox(null, null, null, "9");

        assertEquals(400, response.getStatus());
        InspectionError body = (InspectionError) response.getEntity();
        assertEquals(InspectionErrorCode.DATO_INVALIDO.name(), body.getCodigo());
        assertEquals("La empresa no existe.", body.getMensaje());
    }

    private static InspectionErrorCode code(Action action) {
        return assertThrows(InspectionException.class, action::execute).getCode();
    }

    private static InspectionRestResource resource(InspectionServiceLocal service, CurrentIdentity identity) {
        try {
            InspectionRestResource resource = new InspectionRestResource();
            Field inspection = InspectionRestResource.class.getDeclaredField("inspection");
            inspection.setAccessible(true);
            inspection.set(resource, service);
            Field current = InspectionRestResource.class.getDeclaredField("identity");
            current.setAccessible(true);
            current.set(resource, identity);
            return resource;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @FunctionalInterface
    private interface Action {
        void execute() throws InspectionException;
    }

    private static final class FixedIdentity implements CurrentIdentity {

        private Actor actor;

        FixedIdentity(Actor actor) {
            this.actor = actor;
        }

        @Override
        public Actor current() throws InspectionException {
            if (actor == null) {
                throw InspectionException.unauthenticated();
            }
            return actor;
        }
    }

    private static final class RecordingInspection implements InspectionServiceLocal {

        private final List<String> calls = new ArrayList<>();
        private Actor actor;
        private InboxCriteria criteria;
        private boolean denied;
        private boolean invalid;

        @Override
        public InboxPage getInbox(Actor actor, InboxCriteria criteria) throws InspectionException {
            calls.add("inbox");
            this.actor = actor;
            this.criteria = criteria;
            if (denied) {
                throw InspectionException.unauthorized();
            }
            if (invalid) {
                throw InspectionException.invalidData("La empresa no existe.");
            }
            return new InboxPage(List.of(), 3, 1);
        }

        @Override
        public CaseDetail registerDefense(Actor actor, Long caseId, String text) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<CaseSummary> listMyCases(Actor actor) {
            throw new UnsupportedOperationException();
        }

        @Override
        public CaseDetail getMyCase(Actor actor, Long caseId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public CaseDetail getCase(Actor actor, Long caseId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public CaseDetail resolveCase(Actor actor, Long caseId, ResolutionDecision decision, String grounds, Long version) {
            throw new UnsupportedOperationException();
        }
    }
}
