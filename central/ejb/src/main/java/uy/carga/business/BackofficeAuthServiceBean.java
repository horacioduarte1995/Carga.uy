package uy.carga.business;

import jakarta.ejb.Stateless;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.security.enterprise.identitystore.Pbkdf2PasswordHash;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import uy.carga.business.exception.UnauthorizedException;
import uy.carga.domain.BackofficeUser;
import uy.carga.domain.LoginEvent;
import uy.carga.domain.UserRole;
import uy.carga.mock.SessionUser;

/**
 * Login interno del backoffice. El hash lo calcula el contenedor (Pbkdf2PasswordHash de Soteria);
 * no hay un hasher propio. Este bean no abre ni lee la sesión HTTP.
 */
@Stateless
public class BackofficeAuthServiceBean implements BackofficeAuthServiceLocal {

    public static final String CREDENCIALES_INVALIDAS = "Credenciales inválidas";

    /** Los mismos tres valores que el login de gub.uy. LoginEvent.result admite 10 caracteres. */
    static final String OK = "OK";
    static final String ERROR = "ERROR";
    static final String RECHAZADO = "RECHAZADO";

    private static final Logger LOG = Logger.getLogger(BackofficeAuthServiceBean.class.getName());

    @PersistenceContext(unitName = "centralPersistenceUnit")
    private EntityManager em;

    @Inject
    private Pbkdf2PasswordHash passwords;

    @Override
    public SessionUser autenticar(String username, String password) throws UnauthorizedException {
        String identifier = cortar(username == null ? null : username.trim(), 120);
        try {
            BackofficeUser usuario = identifier == null || identifier.isEmpty() ? null : porUsername(identifier);
            if (usuario == null) {
                throw rechazo(identifier, "usuario inexistente");
            }
            if (!usuario.isActive()) {
                throw rechazo(identifier, "usuario inactivo");
            }
            if (usuario.getRole() != UserRole.AUTHORITY && usuario.getRole() != UserRole.ADMIN) {
                throw rechazo(identifier, "rol no permitido");
            }
            if (!coincide(password, usuario.getPasswordHash())) {
                throw rechazo(identifier, "contraseña incorrecta");
            }
            registrar(identifier, OK, "login");
            return sesion(usuario);
        } catch (UnauthorizedException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            // El mensaje al usuario sigue siendo genérico. El log no lleva la contraseña.
            registrar(identifier, ERROR, "no se pudo verificar");
            LOG.log(Level.WARNING, "Fallo al verificar el login de backoffice identifier=" + identifier, ex);
            throw new UnauthorizedException(CREDENCIALES_INVALIDAS);
        }
    }

    private UnauthorizedException rechazo(String identifier, String detail) {
        registrar(identifier, RECHAZADO, detail);
        return new UnauthorizedException(CREDENCIALES_INVALIDAS);
    }

    /**
     * uid es el username: el Actor del backoffice lo usa para saber quién llama.
     * profileId es el id de BackofficeUser. No es un CitizenProfile: el backoffice
     * no comparte la tabla de ciudadanos ni el login de gub.uy.
     * companyId y companyName quedan nulos porque estos roles no tienen empresa.
     */
    private static SessionUser sesion(BackofficeUser usuario) {
        String nombre = usuario.getFullName();
        if (nombre == null || nombre.isBlank()) {
            nombre = usuario.getUsername();
        }
        return new SessionUser(
                usuario.getId(),
                usuario.getUsername(),
                nombre,
                null,
                null,
                usuario.getRole().name(),
                null,
                null);
    }

    private BackofficeUser porUsername(String username) {
        List<BackofficeUser> usuarios = em.createQuery(
                        "SELECT u FROM BackofficeUser u WHERE u.username = :username", BackofficeUser.class)
                .setParameter("username", username)
                .getResultList();
        return usuarios.isEmpty() ? null : usuarios.get(0);
    }

    /** La contraseña en claro no se guarda ni se loguea. El char[] se borra al terminar. */
    private boolean coincide(String password, String hash) {
        if (password == null || hash == null) {
            return false;
        }
        char[] secret = password.toCharArray();
        try {
            return passwords.verify(secret, hash);
        } finally {
            Arrays.fill(secret, '\0');
        }
    }

    private void registrar(String identifier, String result, String detail) {
        LoginEvent event = new LoginEvent();
        event.setOccurredAt(Instant.now());
        event.setIdentifier(identifier);
        event.setResult(result);
        event.setDetail(cortar(detail, 300));
        em.persist(event);
        LOG.info("Login backoffice " + result + " identifier=" + identifier);
    }

    private static String cortar(String value, int max) {
        if (value == null || value.length() <= max) {
            return value;
        }
        return value.substring(0, max);
    }
}
