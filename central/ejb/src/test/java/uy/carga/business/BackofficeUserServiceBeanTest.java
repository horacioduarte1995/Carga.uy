package uy.carga.business;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.UserRole;

class BackofficeUserServiceBeanTest {

    private static final String CLAVE = "secreta";

    @Test
    void unNoAdminNoGestionaUsuarios() throws Exception {
        BackofficeMemoria memoria = new BackofficeMemoria();
        BackofficeUserServiceBean servicio = servicio(memoria);

        assertThrows(AccessDeniedException.class,
                () -> servicio.listar(new Actor("ana", UserRole.AUTHORITY, null)));
        assertThrows(AccessDeniedException.class,
                () -> servicio.crear(new Actor("ciu", UserRole.CITIZEN, 1L), "ana", "Ana", CLAVE, UserRole.ADMIN));
        assertThrows(AccessDeniedException.class,
                () -> servicio.listar(new Actor("fun", UserRole.OFFICIAL, null)));
        assertThrows(AccessDeniedException.class, () -> servicio.listar(null));
        assertTrue(memoria.usuarios.isEmpty());
    }

    @Test
    void noSeRepiteElUsername() throws Exception {
        BackofficeMemoria memoria = new BackofficeMemoria();
        BackofficeUserServiceBean servicio = servicio(memoria);
        Actor admin = new Actor("root", UserRole.ADMIN, null);

        servicio.crear(admin, "ana", "Ana", CLAVE, UserRole.AUTHORITY);
        BusinessException error = assertThrows(BusinessException.class,
                () -> servicio.crear(admin, "ana", "Otra", "otra-clave", UserRole.ADMIN));

        assertEquals(BackofficeUserServiceBean.DUPLICADO, error.getMessage());
        assertEquals(1, memoria.usuarios.size());
        String hash = memoria.usuarios.get(0).getPasswordHash();
        assertNotEquals(CLAVE, hash);
        assertFalse(hash.contains(CLAVE));
        assertEquals(BackofficeMemoria.hash().generate(CLAVE.toCharArray()), hash);
    }

    @Test
    void noSeDesactivaNiSeDegradaAlUltimoAdmin() throws Exception {
        BackofficeMemoria memoria = new BackofficeMemoria();
        BackofficeUserServiceBean servicio = servicio(memoria);
        Actor admin = new Actor("root", UserRole.ADMIN, null);
        var creado = servicio.crear(admin, "ana", "Ana", CLAVE, UserRole.ADMIN);

        BusinessException baja = assertThrows(BusinessException.class,
                () -> servicio.activar(admin, creado.getId(), false));
        BusinessException rol = assertThrows(BusinessException.class,
                () -> servicio.cambiarRol(admin, creado.getId(), UserRole.AUTHORITY));

        assertEquals(BackofficeUserServiceBean.ULTIMO_ADMIN, baja.getMessage());
        assertEquals(BackofficeUserServiceBean.ULTIMO_ADMIN, rol.getMessage());
        assertTrue(memoria.usuarios.get(0).isActive());
        assertEquals(UserRole.ADMIN, memoria.usuarios.get(0).getRole());
    }

    @Test
    void unAdminNoSeDesactivaASiMismoAunqueHayaOtro() throws Exception {
        BackofficeMemoria memoria = new BackofficeMemoria();
        BackofficeUserServiceBean servicio = servicio(memoria);
        Actor ana = new Actor("ana", UserRole.ADMIN, null);
        var creada = servicio.crear(ana, "ana", "Ana", CLAVE, UserRole.ADMIN);
        servicio.crear(ana, "beto", "Beto", CLAVE, UserRole.ADMIN);

        BusinessException error = assertThrows(BusinessException.class,
                () -> servicio.activar(ana, creada.getId(), false));

        assertEquals(BackofficeUserServiceBean.NO_A_SI_MISMO, error.getMessage());
        assertTrue(memoria.usuarios.get(0).isActive());
    }

    private static BackofficeUserServiceBean servicio(BackofficeMemoria memoria) throws Exception {
        BackofficeUserServiceBean servicio = new BackofficeUserServiceBean();
        memoria.instalar(servicio);
        BackofficeMemoria.passwords(servicio);
        return servicio;
    }
}
