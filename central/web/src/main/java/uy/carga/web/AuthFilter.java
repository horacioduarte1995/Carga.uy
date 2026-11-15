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
import uy.carga.domain.UserRole;
import uy.carga.mock.SessionUser;

/**
 * Deja pasar el login de Keycloak y su callback.
 * gub.uy usaba /login/gubuy; quedó reemplazado por /login/keycloak.
 * El resto pide sesion. El redirect registrado es exactamente http://localhost:8080,
 * sin path, asi que el code vuelve en la raiz y de ahi se reenvia al callback.
 */
@WebFilter(urlPatterns = "/*")
public class AuthFilter implements Filter {

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest http = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;
        String path = path(http);

        if ("/".equals(path) && http.getParameter("code") != null) {
            http.getRequestDispatcher("/login/callback").forward(http, response);
            return;
        }

        HttpSession session = http.getSession(false);
        SessionUser user = session == null
                ? null
                : (SessionUser) session.getAttribute(SessionUser.SESSION_KEY);
        if (user != null) {
            http.setAttribute("user", user);
        }

        if (!isPublic(path) && user == null) {
            resp.sendRedirect(http.getContextPath() + "/login");
            return;
        }
        // AUTHORITY y ADMIN no usan las pantallas JSP del frontoffice. La autorización
        // real sigue en la capa de servicios (AC017); acá solo se evita que se abran.
        if (user != null && esBackoffice(user) && esPantallaDeFrontoffice(path)) {
            resp.sendRedirect(http.getContextPath() + "/");
            return;
        }
        if ((path.startsWith("/waybills") || path.startsWith("/cases"))
                && user != null && user.getCompanyId() == null) {
            resp.sendRedirect(http.getContextPath() + "/profile/company");
            return;
        }
        chain.doFilter(request, response);
    }

    private static boolean esBackoffice(SessionUser user) {
        String role = user.getRole();
        return UserRole.AUTHORITY.name().equals(role) || UserRole.ADMIN.name().equals(role);
    }

    private static boolean esPantallaDeFrontoffice(String path) {
        return path.startsWith("/waybills")
                || path.startsWith("/cases")
                || path.startsWith("/profile/company")
                || path.startsWith("/official")
                || path.startsWith("/driver");
    }

    private static boolean isPublic(String path) {
        return "/".equals(path)
                || "/login".equals(path)
                || "/login/keycloak".equals(path)
                // gub.uy: || "/login/gubuy".equals(path)
                || "/login/callback".equals(path)
                || "/logout".equals(path)
                || "/dev/login".equals(path)
                || path.startsWith("/css/")
                || path.startsWith("/api");
    }

    private static String path(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String context = request.getContextPath();
        String path = uri.substring(context.length());
        return path.isEmpty() ? "/" : path;
    }
}
