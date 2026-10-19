package uy.carga.rest;

import org.junit.jupiter.api.Test;
import uy.carga.business.Actor;
import uy.carga.domain.RolUsuario;
import uy.carga.mock.UsuarioSesion;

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
        UsuarioSesion citizen = new UsuarioSesion(
                4L, "dev-ciudadano-a", "Ciudadano empresa A", null, null, "CIUDADANO", 8L, "Empresa A");

        Actor actor = InspectionIdentity.from(citizen);

        assertEquals("dev-ciudadano-a", actor.getUserId());
        assertEquals(RolUsuario.CIUDADANO, actor.getRole());
        assertEquals(8L, actor.getCompanyId());
    }

    @Test
    void elFuncionarioPuedeNoTenerEmpresa() {
        UsuarioSesion official = new UsuarioSesion(
                1L, "dev-funcionario", "Funcionario de prueba", null, null, "FUNCIONARIO", null, null);

        Actor actor = InspectionIdentity.from(official);

        assertEquals(RolUsuario.FUNCIONARIO, actor.getRole());
        assertNull(actor.getCompanyId());
    }

    @Test
    void sinUsuarioOConRolRotoNoHayActor() {
        assertNull(InspectionIdentity.from(null));
        assertNull(InspectionIdentity.from(
                new UsuarioSesion(1L, "   ", "x", null, null, "CIUDADANO", 1L, "A")));
        assertNull(InspectionIdentity.from(
                new UsuarioSesion(1L, "uid", "x", null, null, "ROL_INVENTADO", 1L, "A")));
    }
}
