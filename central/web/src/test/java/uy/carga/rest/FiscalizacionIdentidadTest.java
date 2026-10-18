package uy.carga.rest;

import org.junit.jupiter.api.Test;
import uy.carga.business.Actor;
import uy.carga.domain.RolUsuario;
import uy.carga.mock.UsuarioSesion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FiscalizacionIdentidadTest {

    @Test
    void elFiltroSoloAplicaAFiscalizacion() {
        assertTrue(FiscalizacionIdentidad.aplica("fiscalizacion"));
        assertTrue(FiscalizacionIdentidad.aplica("fiscalizacion/bandeja"));
        assertTrue(FiscalizacionIdentidad.aplica("/fiscalizacion/casos/1/descargo"));
        assertFalse(FiscalizacionIdentidad.aplica("guias"));
        assertFalse(FiscalizacionIdentidad.aplica("guias/1"));
        assertFalse(FiscalizacionIdentidad.aplica("fiscalizacion-otra"));
        assertFalse(FiscalizacionIdentidad.aplica(""));
        assertFalse(FiscalizacionIdentidad.aplica(null));
    }

    @Test
    void elActorSaleDeLaSesion() {
        UsuarioSesion ciudadano = new UsuarioSesion(
                4L, "dev-ciudadano-a", "Ciudadano empresa A", null, null, "CIUDADANO", 8L, "Empresa A");

        Actor actor = FiscalizacionIdentidad.desde(ciudadano);

        assertEquals("dev-ciudadano-a", actor.getUsuarioId());
        assertEquals(RolUsuario.CIUDADANO, actor.getRol());
        assertEquals(8L, actor.getEmpresaId());
    }

    @Test
    void elFuncionarioPuedeNoTenerEmpresa() {
        UsuarioSesion funcionario = new UsuarioSesion(
                1L, "dev-funcionario", "Funcionario de prueba", null, null, "FUNCIONARIO", null, null);

        Actor actor = FiscalizacionIdentidad.desde(funcionario);

        assertEquals(RolUsuario.FUNCIONARIO, actor.getRol());
        assertNull(actor.getEmpresaId());
    }

    @Test
    void sinUsuarioOConRolRotoNoHayActor() {
        assertNull(FiscalizacionIdentidad.desde(null));
        assertNull(FiscalizacionIdentidad.desde(
                new UsuarioSesion(1L, "   ", "x", null, null, "CIUDADANO", 1L, "A")));
        assertNull(FiscalizacionIdentidad.desde(
                new UsuarioSesion(1L, "uid", "x", null, null, "ROL_INVENTADO", 1L, "A")));
    }
}
