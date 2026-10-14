package uy.carga.rest;

import jakarta.ejb.EJB;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import uy.carga.business.GuiaServiceLocal;
import uy.carga.business.dto.CrearGuiaRequest;
import uy.carga.business.exception.NegocioException;
import uy.carga.domain.Chofer;
import uy.carga.domain.Guia;
import uy.carga.domain.Rubro;
import uy.carga.domain.TipoCarga;
import uy.carga.domain.Vehiculo;

@Path("/guias")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class GuiaRestResource {

    /** Empresa mock hasta integrar gub.uy / JWT. */
    private static final Long EMPRESA_MOCK = 1L;
    private static final String USUARIO_MOCK = "Ciudadano Demo";

    @EJB
    private GuiaServiceLocal guiaService;

    @GET
    public List<Guia> listar() {
        return guiaService.listarPorEmpresa(EMPRESA_MOCK);
    }

    @GET
    @Path("/{id}")
    public Response obtener(@PathParam("id") Long id) {
        try {
            return Response.ok(guiaService.obtener(id)).build();
        } catch (NegocioException e) {
            return error(404, e.getMessage());
        }
    }

    @POST
    public Response crear(CrearGuiaRequest request) {
        try {
            Guia guia = guiaService.crearGuia(EMPRESA_MOCK, USUARIO_MOCK, request);
            return Response.status(Response.Status.CREATED).entity(guia).build();
        } catch (NegocioException e) {
            return error(400, e.getMessage());
        }
    }

    @POST
    @Path("/{id}/asignacion")
    public Response asignar(@PathParam("id") Long id, Map<String, Long> body) {
        try {
            Guia guia = guiaService.asignarVehiculoYChofer(id, body.get("vehiculoId"), body.get("choferId"));
            return Response.ok(guia).build();
        } catch (NegocioException e) {
            return error(400, e.getMessage());
        }
    }

    @GET
    @Path("/catalogos/rubros")
    public List<Rubro> rubros() {
        return guiaService.listarRubros();
    }

    @GET
    @Path("/catalogos/tipos-carga")
    public List<TipoCarga> tiposCarga() {
        return guiaService.listarTiposCarga();
    }

    @GET
    @Path("/{id}/vehiculos-habilitados")
    public Response vehiculos(@PathParam("id") Long id) {
        try {
            List<Vehiculo> list = guiaService.listarVehiculosHabilitados(EMPRESA_MOCK, id);
            return Response.ok(list).build();
        } catch (NegocioException e) {
            return error(400, e.getMessage());
        }
    }

    @GET
    @Path("/catalogos/choferes")
    public List<Chofer> choferes(@QueryParam("empresaId") Long empresaId) {
        return guiaService.listarChoferes(empresaId != null ? empresaId : EMPRESA_MOCK);
    }

    private Response error(int status, String message) {
        Map<String, String> body = new HashMap<>();
        body.put("error", message);
        return Response.status(status).entity(body).build();
    }
}
