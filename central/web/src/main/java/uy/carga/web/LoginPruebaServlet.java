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
import uy.carga.domain.CodigoFiscalizacion;
import uy.carga.mock.LoginPruebaLocal;
import uy.carga.mock.UsuarioSesion;

/**
 * Login de desarrollo, reemplazable por gub.uy. No es OIDC.
 * {@code GET} o {@code POST /dev/login?perfil=funcionario|ciudadano-a|ciudadano-b|chofer}.
 */
@WebServlet("/dev/login")
public class LoginPruebaServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @EJB
    private LoginPruebaLocal loginPrueba;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        ingresar(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        ingresar(req, resp);
    }

    private void ingresar(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try {
            UsuarioSesion usuario = loginPrueba.ingresar(req.getParameter("perfil"));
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
                    .add("codigo", CodigoFiscalizacion.DATO_INVALIDO.name())
                    .add("mensaje", ex.getMessage())
                    .build()
                    .toString());
        }
    }
}
