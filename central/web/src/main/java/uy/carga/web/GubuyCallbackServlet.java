package uy.carga.web;

import jakarta.ejb.EJB;
import jakarta.json.JsonObject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.logging.Level;
import java.util.logging.Logger;
import uy.carga.business.AuthServiceLocal;
import uy.carga.domain.PerfilCiudadano;
import uy.carga.mock.UsuarioSesion;
import uy.carga.web.oidc.GubuyCliente;
import uy.carga.web.oidc.GubuyException;
import uy.carga.web.oidc.IdentidadGubuy;

@WebServlet("/login/callback")
public class GubuyCallbackServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final Logger LOG = Logger.getLogger(GubuyCallbackServlet.class.getName());

    @EJB
    private AuthServiceLocal auth;

    private final GubuyCliente cliente = new GubuyCliente();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String error = req.getParameter("error");
        if (error != null && !error.isBlank()) {
            auth.registrarEvento(null, "ERROR", error);
            redirigirError(req, resp, "gub.uy rechazo el ingreso.");
            return;
        }

        HttpSession session = req.getSession(false);
        String esperado = session == null ? null : (String) session.getAttribute(SesionWeb.STATE);
        String recibido = req.getParameter("state");
        if (esperado == null || !esperado.equals(recibido)) {
            auth.registrarEvento(null, "ERROR", "state invalido");
            redirigirError(req, resp, "El state no coincide. Volve a iniciar sesion.");
            return;
        }

        String code = req.getParameter("code");
        if (code == null || code.isBlank()) {
            auth.registrarEvento(null, "ERROR", "sin code");
            redirigirError(req, resp, "gub.uy no devolvio el codigo de autorizacion.");
            return;
        }

        try {
            GubuyCliente.Token token = cliente.canjear(code);
            JsonObject claims = cliente.validarIdToken(token.idToken());
            JsonObject userinfo = null;
            try {
                userinfo = cliente.userinfo(token.accessToken());
            } catch (GubuyException ex) {
                LOG.warning("userinfo no disponible, se usan los claims del id_token");
            }
            IdentidadGubuy identidad = IdentidadGubuy.desde(userinfo, claims);

            PerfilCiudadano perfil = auth.buscarPorUid(identidad.getUid());
            if (perfil == null) {
                perfil = auth.alta(identidad.getUid(), identidad.getNombre(), identidad.getEmail(), identidad.getCedula());
            }
            auth.registrarEvento(identidad.getUid(), "OK", "inicio de sesion");

            UsuarioSesion usuario = UsuarioSesion.desde(perfil);
            SesionWeb.iniciar(req, usuario, token.idToken());
            resp.sendRedirect(req.getContextPath() + usuario.getHome());
        } catch (GubuyException ex) {
            auth.registrarEvento(null, "ERROR", ex.getMessage());
            redirigirError(req, resp, ex.getMessage());
        } catch (RuntimeException ex) {
            LOG.log(Level.SEVERE, "Error al cerrar el login con gub.uy", ex);
            auth.registrarEvento(null, "ERROR", "error interno");
            redirigirError(req, resp, "No se pudo completar el inicio de sesion.");
        }
    }

    private static void redirigirError(HttpServletRequest req, HttpServletResponse resp, String mensaje)
            throws IOException {
        resp.sendRedirect(req.getContextPath() + "/login?error="
                + URLEncoder.encode(mensaje, StandardCharsets.UTF_8));
    }
}
