package uy.carga.web;

import jakarta.ejb.EJB;
import jakarta.json.Json;
import jakarta.json.JsonObjectBuilder;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import uy.carga.business.exception.NegocioException;
import uy.carga.domain.InspectionErrorCode;
import uy.carga.mock.TestLoginLocal;
import uy.carga.mock.UsuarioSesion;

/**
 * Login de desarrollo, reemplazable por gub.uy. No es OIDC.
 * {@code GET} o {@code POST /dev/login?perfil=funcionario|ciudadano-a|ciudadano-b|chofer}.
 */
@WebServlet("/dev/login")
public class TestLoginServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @EJB
    private TestLoginLocal testLogin;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        signIn(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        signIn(req, resp);
    }

    private void signIn(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try {
            UsuarioSesion usuario = testLogin.signIn(req.getParameter("perfil"));
            SesionWeb.iniciar(req, usuario, null);
            resp.setStatus(HttpServletResponse.SC_OK);
            resp.setContentType("application/json");
            resp.setCharacterEncoding("UTF-8");
            JsonObjectBuilder cuerpo = Json.createObjectBuilder()
                    .add("usuarioId", usuario.getUid())
                    .add("rol", usuario.getRol());
            if (usuario.getEmpresaId() == null) {
                cuerpo.addNull("empresaId");
            } else {
                cuerpo.add("empresaId", usuario.getEmpresaId());
            }
            resp.getWriter().write(cuerpo.build().toString());
        } catch (NegocioException ex) {
            resp.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            resp.setContentType("application/json");
            resp.setCharacterEncoding("UTF-8");
            resp.getWriter().write(Json.createObjectBuilder()
                    .add("codigo", InspectionErrorCode.DATO_INVALIDO.name())
                    .add("mensaje", ex.getMessage())
                    .build()
                    .toString());
        }
    }
}
