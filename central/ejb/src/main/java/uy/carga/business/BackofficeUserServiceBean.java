package uy.carga.business;

import jakarta.ejb.Stateless;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.security.enterprise.identitystore.Pbkdf2PasswordHash;
import java.util.Arrays;
import java.util.List;
import java.util.logging.Logger;
import uy.carga.business.dto.BackofficeUserView;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.BackofficeUser;
import uy.carga.domain.UserRole;

/**
 * Gestión de usuarios del backoffice. La autorización está en este bean:
 * si el Actor no es ADMIN, ninguna operación sigue, aunque el filtro o el JSP la muestren.
 * No usa InspectionAudit (eso es solo de fiscalización). No borra filas: la baja es active=false.
 */
@Stateless
public class BackofficeUserServiceBean implements BackofficeUserServiceLocal {

    static final String DUPLICADO = "Ya existe un usuario con ese nombre.";
    static final String ULTIMO_ADMIN = "Tiene que quedar al menos un administrador activo.";
    static final String NO_A_SI_MISMO = "No podés desactivarte ni cambiar tu propio rol.";

    private static final Logger LOG = Logger.getLogger(BackofficeUserServiceBean.class.getName());

    @PersistenceContext(unitName = "centralPersistenceUnit")
    private EntityManager em;

    @Inject
    private Pbkdf2PasswordHash passwords;

    @Override
    public BackofficeUserView crear(Actor actor, String username, String fullName, String password, UserRole role)
            throws AccessDeniedException, BusinessException {
        exigirAdmin(actor);
        String nombreUsuario = username(username);
        rolDeBackoffice(role);
        if (password == null || password.isBlank()) {
            throw new BusinessException("La contraseña es obligatoria.");
        }
        if (porUsername(nombreUsuario) != null) {
            registrar(actor, "crear", nombreUsuario, "rechazado");
            throw new BusinessException(DUPLICADO);
        }
        BackofficeUser usuario = new BackofficeUser();
        usuario.setUsername(nombreUsuario);
        usuario.setFullName(nombre(fullName));
        usuario.setRole(role);
        usuario.setActive(true);
        usuario.setPasswordHash(hash(password));
        em.persist(usuario);
        em.flush();
        registrar(actor, "crear", nombreUsuario, "ok");
        return vista(usuario);
    }

    @Override
    public BackofficeUserView modificar(Actor actor, Long id, String fullName)
            throws AccessDeniedException, BusinessException {
        exigirAdmin(actor);
        BackofficeUser usuario = requerido(id);
        usuario.setFullName(nombre(fullName));
        registrar(actor, "modificar", usuario.getUsername(), "ok");
        return vista(usuario);
    }

    @Override
    public BackofficeUserView cambiarRol(Actor actor, Long id, UserRole role)
            throws AccessDeniedException, BusinessException {
        exigirAdmin(actor);
        rolDeBackoffice(role);
        BackofficeUser usuario = requerido(id);
        controlarBajaDeAdmin(actor, usuario, role == UserRole.ADMIN && usuario.isActive(), "cambiar rol");
        usuario.setRole(role);
        registrar(actor, "cambiar rol", usuario.getUsername(), role.name());
        return vista(usuario);
    }

    @Override
    public BackofficeUserView activar(Actor actor, Long id, boolean activo)
            throws AccessDeniedException, BusinessException {
        exigirAdmin(actor);
        BackofficeUser usuario = requerido(id);
        controlarBajaDeAdmin(actor, usuario, usuario.getRole() == UserRole.ADMIN && activo, "activar");
        usuario.setActive(activo);
        registrar(actor, activo ? "activar" : "desactivar", usuario.getUsername(), "ok");
        return vista(usuario);
    }

    @Override
    public void restablecerContrasena(Actor actor, Long id, String password)
            throws AccessDeniedException, BusinessException {
        exigirAdmin(actor);
        if (password == null || password.isBlank()) {
            throw new BusinessException("La contraseña es obligatoria.");
        }
        BackofficeUser usuario = requerido(id);
        usuario.setPasswordHash(hash(password));
        registrar(actor, "restablecer contraseña", usuario.getUsername(), "ok");
    }

    @Override
    public BackofficeUserView consultar(Actor actor, Long id) throws AccessDeniedException, BusinessException {
        exigirAdmin(actor);
        return vista(requerido(id));
    }

    @Override
    public List<BackofficeUserView> listar(Actor actor) throws AccessDeniedException {
        exigirAdmin(actor);
        return em.createQuery("SELECT u FROM BackofficeUser u ORDER BY u.username", BackofficeUser.class)
                .getResultList()
                .stream()
                .map(BackofficeUserServiceBean::vista)
                .toList();
    }

    /** Actor.userId es el username con el que entró al backoffice. */
    private void controlarBajaDeAdmin(Actor actor, BackofficeUser usuario, boolean sigueAdminActivo, String accion)
            throws BusinessException {
        boolean eraAdminActivo = usuario.getRole() == UserRole.ADMIN && usuario.isActive();
        if (!eraAdminActivo || sigueAdminActivo) {
            return;
        }
        if (usuario.getUsername().equals(actor.getUserId())) {
            registrar(actor, accion, usuario.getUsername(), "rechazado");
            throw new BusinessException(NO_A_SI_MISMO);
        }
        if (otrosAdminsActivos(usuario.getId()) == 0) {
            registrar(actor, accion, usuario.getUsername(), "rechazado");
            throw new BusinessException(ULTIMO_ADMIN);
        }
    }

    private long otrosAdminsActivos(Long id) {
        Long cantidad = em.createQuery(
                        "SELECT COUNT(u) FROM BackofficeUser u "
                                + "WHERE u.role = :role AND u.active = true AND u.id <> :id",
                        Long.class)
                .setParameter("role", UserRole.ADMIN)
                .setParameter("id", id)
                .getSingleResult();
        return cantidad == null ? 0 : cantidad;
    }

    private BackofficeUser requerido(Long id) throws BusinessException {
        BackofficeUser usuario = id == null ? null : em.find(BackofficeUser.class, id);
        if (usuario == null) {
            throw new BusinessException("No existe el usuario.");
        }
        return usuario;
    }

    private BackofficeUser porUsername(String username) {
        List<BackofficeUser> usuarios = em.createQuery(
                        "SELECT u FROM BackofficeUser u WHERE u.username = :username", BackofficeUser.class)
                .setParameter("username", username)
                .getResultList();
        return usuarios.isEmpty() ? null : usuarios.get(0);
    }

    private static void exigirAdmin(Actor actor) throws AccessDeniedException {
        if (actor == null || actor.getRole() != UserRole.ADMIN) {
            throw new AccessDeniedException("Solo un administrador puede gestionar usuarios.");
        }
    }

    private static void rolDeBackoffice(UserRole role) throws BusinessException {
        if (role != UserRole.AUTHORITY && role != UserRole.ADMIN) {
            throw new BusinessException("El rol tiene que ser AUTHORITY o ADMIN.");
        }
    }

    private static String username(String username) throws BusinessException {
        if (username == null || username.isBlank()) {
            throw new BusinessException("El nombre de usuario es obligatorio.");
        }
        String nombre = username.trim();
        if (nombre.length() > 60) {
            throw new BusinessException("El nombre de usuario supera los 60 caracteres.");
        }
        return nombre;
    }

    private static String nombre(String fullName) throws BusinessException {
        if (fullName == null || fullName.isBlank()) {
            return null;
        }
        String nombre = fullName.trim();
        if (nombre.length() > 200) {
            throw new BusinessException("El nombre supera los 200 caracteres.");
        }
        return nombre;
    }

    /** El hash se arma solo al crear o al restablecer. La contraseña en claro no se loguea. */
    private String hash(String password) {
        char[] secret = password.toCharArray();
        try {
            return passwords.generate(secret);
        } finally {
            Arrays.fill(secret, '\0');
        }
    }

    private static BackofficeUserView vista(BackofficeUser usuario) {
        return new BackofficeUserView(
                usuario.getId(),
                usuario.getUsername(),
                usuario.getFullName(),
                usuario.getRole(),
                usuario.isActive());
    }

    private static void registrar(Actor actor, String accion, String sobre, String resultado) {
        LOG.info("Backoffice usuario=" + actor.getUserId() + " accion=" + accion + " sobre=" + sobre
                + " resultado=" + resultado);
    }
}
