package uy.carga.business;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import uy.carga.business.exception.UnauthorizedException;
import uy.carga.domain.BackofficeUser;
import uy.carga.domain.LoginEvent;
import uy.carga.domain.UserRole;
import uy.carga.mock.SessionUser;

class BackofficeAuthServiceBeanTest {

    @Test
    void usuarioInexistenteRechazaYNoDiceSiExiste() throws Exception {
        BackofficeMemoria memoria = new BackofficeMemoria();
        UnauthorizedException error = assertThrows(UnauthorizedException.class,
                () -> servicio(memoria).autenticar("nadie", "secreta"));

        assertEquals(BackofficeAuthServiceBean.CREDENCIALES_INVALIDAS, error.getMessage());
        assertEquals("RECHAZADO", unico(memoria).getResult());
        assertEquals("usuario inexistente", unico(memoria).getDetail());
        assertEquals("nadie", unico(memoria).getIdentifier());
        assertTrue(unico(memoria).getResult().length() <= 10);
        assertFalse(unico(memoria).getDetail().contains("secreta"));
    }

    @Test
    void usuarioInactivoRecibeElMismoMensaje() throws Exception {
        BackofficeMemoria memoria = new BackofficeMemoria();
        memoria.usuarios.add(usuario(7L, "ana", "Ana", UserRole.ADMIN, false, "secreta"));

        UnauthorizedException error = assertThrows(UnauthorizedException.class,
                () -> servicio(memoria).autenticar("ana", "secreta"));

        assertEquals(BackofficeAuthServiceBean.CREDENCIALES_INVALIDAS, error.getMessage());
        assertEquals("RECHAZADO", unico(memoria).getResult());
        assertEquals("usuario inactivo", unico(memoria).getDetail());
    }

    @Test
    void claveIncorrectaNoAbreSesion() throws Exception {
        BackofficeMemoria memoria = new BackofficeMemoria();
        memoria.usuarios.add(usuario(7L, "ana", "Ana", UserRole.AUTHORITY, true, "secreta"));

        UnauthorizedException error = assertThrows(UnauthorizedException.class,
                () -> servicio(memoria).autenticar("ana", "otra"));

        assertEquals(BackofficeAuthServiceBean.CREDENCIALES_INVALIDAS, error.getMessage());
        assertEquals("RECHAZADO", unico(memoria).getResult());
        assertEquals("contraseña incorrecta", unico(memoria).getDetail());
        assertFalse(unico(memoria).getDetail().contains("otra"));
    }

    @Test
    void claveCorrectaDevuelveLaSesion() throws Exception {
        BackofficeMemoria memoria = new BackofficeMemoria();
        memoria.usuarios.add(usuario(7L, "ana", "Ana Admin", UserRole.ADMIN, true, "secreta"));

        SessionUser sesion = servicio(memoria).autenticar("ana", "secreta");

        // profileId es el id del BackofficeUser, no de un CitizenProfile.
        assertEquals(7L, sesion.getProfileId());
        assertEquals("ana", sesion.getUid());
        assertEquals("Ana Admin", sesion.getName());
        assertEquals("ADMIN", sesion.getRole());
        assertNull(sesion.getCompanyId());
        assertNull(sesion.getCompanyName());
        assertEquals("/backoffice", sesion.getHome());
        assertEquals("OK", unico(memoria).getResult());
        assertEquals("login", unico(memoria).getDetail());
    }

    @Test
    void elInicioDelBackofficeNoCaeEnLaEmpresa() {
        assertEquals("/backoffice", sesion("AUTHORITY").getHome());
        assertEquals("/backoffice", sesion("ADMIN").getHome());
        assertEquals("/profile/company", sesion("OFFICIAL").getHome());
        assertEquals("/official",
                new SessionUser(1L, "u", "n", null, null, "OFFICIAL", 5L, "Acme").getHome());
        assertEquals("/driver",
                new SessionUser(1L, "u", "n", null, null, "DRIVER", 5L, "Acme").getHome());
        assertEquals("/waybills",
                new SessionUser(1L, "u", "n", null, null, "CITIZEN", 5L, "Acme").getHome());
    }

    private static SessionUser sesion(String role) {
        return new SessionUser(1L, "u", "n", null, null, role, null, null);
    }

    private static BackofficeAuthServiceBean servicio(BackofficeMemoria memoria) throws Exception {
        BackofficeAuthServiceBean servicio = new BackofficeAuthServiceBean();
        memoria.instalar(servicio);
        BackofficeMemoria.passwords(servicio);
        return servicio;
    }

    private static BackofficeUser usuario(
            long id, String username, String fullName, UserRole role, boolean active, String password)
            throws Exception {
        BackofficeUser usuario = new BackofficeUser();
        usuario.setUsername(username);
        usuario.setFullName(fullName);
        usuario.setRole(role);
        usuario.setActive(active);
        usuario.setPasswordHash(BackofficeMemoria.hash().generate(password.toCharArray()));
        FieldId.set(usuario, id);
        return usuario;
    }

    private static LoginEvent unico(BackofficeMemoria memoria) {
        assertEquals(1, memoria.eventos.size());
        return memoria.eventos.get(0);
    }

    /** El id no tiene setter: lo asigna la base. En la prueba se fija por reflexión. */
    private static final class FieldId {
        private static void set(BackofficeUser usuario, long id) throws Exception {
            java.lang.reflect.Field field = BackofficeUser.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(usuario, id);
        }
    }
}
