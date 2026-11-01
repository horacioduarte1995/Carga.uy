package uy.carga.web;

import jakarta.ejb.EJB;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import uy.carga.business.Actor;
import uy.carga.business.BackofficeUserServiceLocal;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.UserRole;

/**
 * Formularios del administrador. La autorización de verdad está en BackofficeUserServiceLocal;
 * este servlet solo arma el Actor a partir de la sesión y no loguea la contraseña.
 */
@WebServlet("/backoffice/users")
public class BackofficeUsersServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    static final String ERROR = "backofficeError";

    @EJB
    private BackofficeUserServiceLocal users;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.sendRedirect(req.getContextPath() + "/backoffice");
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException, ServletException {
        req.setCharacterEncoding("UTF-8");
        Actor actor = BackofficeAuthFilter.actor(req);
        if (actor == null) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        String accion = req.getParameter("accion");
        try {
            switch (accion == null ? "" : accion) {
                case "crear" -> users.crear(
                        actor,
                        req.getParameter("username"),
                        req.getParameter("fullName"),
                        req.getParameter("password"),
                        rol(req));
                case "modificar" -> users.modificar(actor, id(req), req.getParameter("fullName"));
                case "rol" -> users.cambiarRol(actor, id(req), rol(req));
                case "activo" -> users.activar(actor, id(req), Boolean.parseBoolean(req.getParameter("active")));
                case "clave" -> users.restablecerContrasena(actor, id(req), req.getParameter("password"));
                default -> throw new BusinessException("Acción desconocida.");
            }
            resp.sendRedirect(req.getContextPath() + "/backoffice?listo=1");
        } catch (AccessDeniedException ex) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN);
        } catch (BusinessException ex) {
            req.getSession().setAttribute(ERROR, ex.getMessage());
            resp.sendRedirect(req.getContextPath() + "/backoffice");
        }
    }

    private static Long id(HttpServletRequest req) throws BusinessException {
        String value = req.getParameter("id");
        if (value == null || value.isBlank()) {
            throw new BusinessException("Falta el usuario.");
        }
        try {
            return Long.valueOf(value.trim());
        } catch (NumberFormatException ex) {
            throw new BusinessException("El usuario no es válido.");
        }
    }

    private static UserRole rol(HttpServletRequest req) throws BusinessException {
        String value = req.getParameter("role");
        if (value == null || value.isBlank()) {
            throw new BusinessException("Tenés que indicar un rol.");
        }
        try {
            return UserRole.valueOf(value);
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("El rol tiene que ser AUTHORITY o ADMIN.");
        }
    }
}
