package uy.carga.persistence;

import jakarta.ejb.Stateless;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.security.enterprise.identitystore.Pbkdf2PasswordHash;
import java.util.Arrays;
import java.util.logging.Logger;
import uy.carga.domain.BackofficeUser;
import uy.carga.domain.UserRole;

/**
 * Carga inicial de un ADMIN y una AUTHORITY. Si ya hay filas en backoffice_user, no hace nada.
 * Usuario y contraseña salen del entorno. Ninguna contraseña está en el código.
 */
@Stateless
public class BackofficeSeedBean {

    private static final Logger LOG = Logger.getLogger(BackofficeSeedBean.class.getName());

    @PersistenceContext(unitName = "centralPersistenceUnit")
    private EntityManager em;

    @Inject
    private Pbkdf2PasswordHash passwords;

    public void load() {
        Long cantidad = em.createQuery("SELECT COUNT(u) FROM BackofficeUser u", Long.class).getSingleResult();
        if (cantidad != null && cantidad > 0) {
            LOG.info("Ya hay usuarios de backoffice. No se cargan de nuevo.");
            return;
        }
        crearSiHayClave("BACKOFFICE_ADMIN_USER", "BACKOFFICE_ADMIN_PASSWORD", UserRole.ADMIN, "Administrador");
        crearSiHayClave(
                "BACKOFFICE_AUTHORITY_USER", "BACKOFFICE_AUTHORITY_PASSWORD", UserRole.AUTHORITY, "Autoridad");
    }

    private void crearSiHayClave(String userVar, String passwordVar, UserRole role, String fullName) {
        String password = System.getenv(passwordVar);
        if (password == null || password.isBlank()) {
            LOG.warning("No se crea el usuario " + role + ": falta la variable " + passwordVar + ".");
            return;
        }
        String username = System.getenv(userVar);
        if (username == null || username.isBlank()) {
            LOG.warning("No se crea el usuario " + role + ": falta la variable " + userVar + ".");
            return;
        }
        String nombre = username.trim();
        if (nombre.length() > 60) {
            LOG.warning("No se crea el usuario " + role + ": " + userVar + " supera los 60 caracteres.");
            return;
        }
        BackofficeUser usuario = new BackofficeUser();
        usuario.setUsername(nombre);
        usuario.setFullName(fullName);
        usuario.setRole(role);
        usuario.setActive(true);
        char[] secret = password.toCharArray();
        try {
            usuario.setPasswordHash(passwords.generate(secret));
        } finally {
            Arrays.fill(secret, '\0');
        }
        em.persist(usuario);
        LOG.info("Usuario de backoffice creado: " + nombre + " rol=" + role);
    }
}
