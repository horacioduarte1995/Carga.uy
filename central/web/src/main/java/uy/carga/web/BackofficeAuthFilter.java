package uy.carga.web;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import uy.carga.business.Actor;
import uy.carga.domain.UserRole;
import uy.carga.mock.SessionUser;

/**
 * Protege /backoffice. El login y el logout pasan. El resto pide una sesión AUTHORITY o ADMIN.
 * Las pantallas de usuarios piden ADMIN y las de reportes, AUTHORITY.
 * /backoffice exacto va aparte: el patrón /backoffice/* no cubre esa URL en todos los contenedores.
 */
@WebFilter(urlPatterns = {"/backoffice", "/backoffice/*"})
public class BackofficeAuthFilter implements Filter {

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest http = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;
        String path = path(http);
        if (esPublico(path)) {
            chain.doFilter(request, response);
            return;
        }
        SessionUser user = usuario(http);
        if (user == null) {
            resp.sendRedirect(http.getContextPath() + "/backoffice/login");
            return;
        }
        if (!esRolDeBackoffice(user)) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        if (path.startsWith("/backoffice/users") && !UserRole.ADMIN.name().equals(user.getRole())) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        if (path.startsWith("/backoffice/reports") && !UserRole.AUTHORITY.name().equals(user.getRole())) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        chain.doFilter(request, response);
    }

    static boolean esRolDeBackoffice(SessionUser user) {
        if (user == null) {
            return false;
        }
        String role = user.getRole();
        return UserRole.AUTHORITY.name().equals(role) || UserRole.ADMIN.name().equals(role);
    }

    static SessionUser usuario(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        }
        Object value = session.getAttribute(SessionUser.SESSION_KEY);
        return value instanceof SessionUser user ? user : null;
    }

    /** userId del Actor es el username. El servicio lo usa para no dejarte bajar tu propio admin. */
    static Actor actor(HttpServletRequest request) {
        SessionUser user = usuario(request);
        if (user == null || user.getUid() == null || user.getUid().isBlank() || user.getRole() == null) {
            return null;
        }
        try {
            return new Actor(user.getUid(), UserRole.valueOf(user.getRole()), user.getCompanyId());
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static boolean esPublico(String path) {
        return "/backoffice/login".equals(path) || "/backoffice/logout".equals(path);
    }

    private static String path(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String context = request.getContextPath();
        String path = uri.substring(context.length());
        return path.isEmpty() ? "/" : path;
    }
}
