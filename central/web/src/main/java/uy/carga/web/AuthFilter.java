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
import uy.carga.mock.UsuarioSesion;

/**
 * Deja pasar el login y el callback de gub.uy. El resto pide sesion.
 * El redirect registrado es exactamente http://localhost:8080, sin path,
 * asi que el code vuelve en la raiz y de ahi se reenvia al callback.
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
        UsuarioSesion usuario = session == null
                ? null
                : (UsuarioSesion) session.getAttribute(UsuarioSesion.SESSION_KEY);
        if (usuario != null) {
            http.setAttribute("usuario", usuario);
        }

        if (!publica(path) && usuario == null) {
            resp.sendRedirect(http.getContextPath() + "/login");
            return;
        }
        if (path.startsWith("/viajes") && usuario != null && usuario.getEmpresaId() == null) {
            resp.sendRedirect(http.getContextPath() + "/perfil/empresa");
            return;
        }
        chain.doFilter(request, response);
    }

    private static boolean publica(String path) {
        return "/".equals(path)
                || "/login".equals(path)
                || "/login/gubuy".equals(path)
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
