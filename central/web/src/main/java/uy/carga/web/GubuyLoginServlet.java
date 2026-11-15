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
import uy.carga.web.oidc.GubuyClient;
import uy.carga.web.oidc.GubuyConfig;

@WebServlet("/login/keycloak")
// gub.uy: @WebServlet("/login/gubuy")
public class GubuyLoginServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private final GubuyClient client = new GubuyClient();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String mobileReturn = "mobile".equals(req.getParameter("client"))
                ? WebSession.mobileReturn(req.getParameter("return"))
                : null;
        if ("mobile".equals(req.getParameter("client")) && mobileReturn == null) {
            mobileReturn = "carga://auth";
        }
        if (!GubuyConfig.secretConfigured()) {
            sendError(req, resp, mobileReturn, "Falta configurar el cliente de Keycloak.");
            return;
        }
        byte[] bytes = new byte[16];
        new SecureRandom().nextBytes(bytes);
        StringBuilder state = new StringBuilder();
        for (byte b : bytes) {
            state.append(String.format("%02x", b));
        }
        String redirectUri = redirectUri(req);
        req.getSession(true).setAttribute(WebSession.STATE, state.toString());
        req.getSession(false).setAttribute(WebSession.REDIRECT_URI, redirectUri);
        if (mobileReturn != null) {
            req.getSession(false).setAttribute(WebSession.MOBILE_RETURN, mobileReturn);
        }
        resp.sendRedirect(client.authorizationUrl(state.toString(), redirectUri, req.getServerName()));
    }

    /** La vuelta tiene que ser el host que abrió el navegador, y el puerto del central. */
    static String redirectUri(HttpServletRequest req) {
        String host = req.getServerName();
        int port = req.getServerPort();
        if (port == 8080 && ("localhost".equals(host) || "127.0.0.1".equals(host) || "10.0.2.2".equals(host))) {
            return req.getScheme() + "://" + host + ":" + port;
        }
        return GubuyConfig.redirectUri();
    }

    private static void sendError(HttpServletRequest req, HttpServletResponse resp, String mobileReturn, String message)
            throws IOException {
        if (mobileReturn != null) {
            resp.sendRedirect(WebSession.mobileRedirect(mobileReturn, "error", message));
            return;
        }
        resp.sendRedirect(req.getContextPath() + "/login?error=" + enc(message));
    }

    private static String enc(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
