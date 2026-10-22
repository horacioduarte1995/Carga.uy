package uy.carga.rest;

import org.junit.jupiter.api.Test;
import uy.carga.business.Actor;
import uy.carga.domain.UserRole;
import uy.carga.mock.SessionUser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InspectionIdentityTest {

    @Test
    void elFiltroSoloAplicaAFiscalizacion() {
        assertTrue(InspectionIdentity.applies("inspection"));
        assertTrue(InspectionIdentity.applies("inspection/inbox"));
        assertTrue(InspectionIdentity.applies("/inspection/cases/1/defense"));
        assertFalse(InspectionIdentity.applies("guias"));
        assertFalse(InspectionIdentity.applies("guias/1"));
        assertFalse(InspectionIdentity.applies("fiscalizacion-otra"));
        assertFalse(InspectionIdentity.applies(""));
        assertFalse(InspectionIdentity.applies(null));
    }

    @Test
    void elActorSaleDeLaSesion() {
        SessionUser citizen = new SessionUser(
                4L, "dev-ciudadano-a", "Ciudadano empresa A", null, null, "CITIZEN", 8L, "Empresa A");

        Actor actor = InspectionIdentity.from(citizen);

        assertEquals("dev-ciudadano-a", actor.getUserId());
        assertEquals(UserRole.CITIZEN, actor.getRole());
        assertEquals(8L, actor.getCompanyId());
    }

    @Test
    void elFuncionarioPuedeNoTenerEmpresa() {
        SessionUser official = new SessionUser(
                1L, "dev-funcionario", "Funcionario de prueba", null, null, "OFFICIAL", null, null);

        Actor actor = InspectionIdentity.from(official);

        assertEquals(UserRole.OFFICIAL, actor.getRole());
        assertNull(actor.getCompanyId());
    }

    @Test
    void sinUsuarioOConRolRotoNoHayActor() {
        assertNull(InspectionIdentity.from(null));
        assertNull(InspectionIdentity.from(
                new SessionUser(1L, "   ", "x", null, null, "CITIZEN", 1L, "A")));
        assertNull(InspectionIdentity.from(
                new SessionUser(1L, "uid", "x", null, null, "ROL_INVENTADO", 1L, "A")));
    }
}
