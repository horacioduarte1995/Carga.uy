package uy.carga.web;

import jakarta.ejb.EJB;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import uy.carga.business.GuiaServiceLocal;
import uy.carga.business.dto.CrearGuiaRequest;
import uy.carga.business.exception.NegocioException;
import uy.carga.domain.Guia;
import uy.carga.mock.UsuarioSesion;

@WebServlet("/viajes/nueva")
public class NuevaGuiaServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @EJB
    private GuiaServiceLocal guiaService;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        cargarCatalogos(req);
        req.getRequestDispatcher("/WEB-INF/jsp/nueva-guia.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        UsuarioSesion usuario = (UsuarioSesion) req.getSession().getAttribute(UsuarioSesion.SESSION_KEY);

        CrearGuiaRequest request = new CrearGuiaRequest();
        try {
            request.setRubroId(parseLong(req.getParameter("rubroId")));
            request.setTipoCargaId(parseLong(req.getParameter("tipoCargaId")));
            request.setVolumen(parseDecimal(req.getParameter("volumen")));
            request.setFechaViaje(parseDate(req.getParameter("fechaViaje")));
            request.setOrigen(req.getParameter("origen"));
            request.setDestino(req.getParameter("destino"));

            Guia guia = guiaService.crearGuia(usuario.getEmpresaId(), usuario.getNombre(), request);

            String accion = req.getParameter("accion");
            if ("asignar".equals(accion)) {
                resp.sendRedirect(req.getContextPath() + "/viajes/asignar?id=" + guia.getId());
            } else {
                resp.sendRedirect(req.getContextPath() + "/viajes?creada=" + guia.getId());
            }
        } catch (NegocioException | IllegalArgumentException ex) {
            req.setAttribute("error", ex.getMessage());
            req.setAttribute("form", request);
            cargarCatalogos(req);
            req.getRequestDispatcher("/WEB-INF/jsp/nueva-guia.jsp").forward(req, resp);
        }
    }

    private void cargarCatalogos(HttpServletRequest req) {
        UsuarioSesion usuario = (UsuarioSesion) req.getSession().getAttribute(UsuarioSesion.SESSION_KEY);
        req.setAttribute("usuario", usuario);
        req.setAttribute("rubros", guiaService.listarRubros());
        req.setAttribute("tiposCarga", guiaService.listarTiposCarga());
    }

    private Long parseLong(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return Long.valueOf(value);
    }

    private BigDecimal parseDecimal(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return new BigDecimal(value.replace(',', '.'));
    }

    private LocalDate parseDate(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return LocalDate.parse(value);
    }
}
