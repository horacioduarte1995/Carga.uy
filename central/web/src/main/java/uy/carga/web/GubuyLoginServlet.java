package uy.carga.web;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import uy.carga.web.oidc.GubuyCliente;
import uy.carga.web.oidc.GubuyConfig;

@WebServlet("/login/gubuy")
public class GubuyLoginServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private final GubuyCliente cliente = new GubuyCliente();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (!GubuyConfig.secretoConfigurado()) {
            resp.sendRedirect(req.getContextPath() + "/login?error=" + enc("Falta configurar el cliente de gub.uy."));
            return;
        }
        byte[] bytes = new byte[16];
        new SecureRandom().nextBytes(bytes);
        StringBuilder state = new StringBuilder();
        for (byte b : bytes) {
            state.append(String.format("%02x", b));
        }
        req.getSession(true).setAttribute(SesionWeb.STATE, state.toString());
        resp.sendRedirect(cliente.urlAutorizacion(state.toString()));
    }

    private static String enc(String valor) {
        return URLEncoder.encode(valor, StandardCharsets.UTF_8);
    }
}
