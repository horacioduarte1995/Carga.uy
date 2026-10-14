package uy.carga.web;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import uy.carga.mock.UsuarioSesion;

/**
 * Mock de autenticacion: inyecta un ciudadano asociado a la empresa demo (id=1).
 */
@WebFilter(urlPatterns = {"/*"})
public class MockAuthFilter implements Filter {

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest http = (HttpServletRequest) request;
        HttpSession session = http.getSession(true);

        if (session.getAttribute(UsuarioSesion.SESSION_KEY) == null) {
            session.setAttribute(
                    UsuarioSesion.SESSION_KEY,
                    new UsuarioSesion(
                            "Ciudadano Demo",
                            "11223344",
                            1L,
                            "Transportes del Litoral S.A."));
        }

        chain.doFilter(request, response);
    }
}
