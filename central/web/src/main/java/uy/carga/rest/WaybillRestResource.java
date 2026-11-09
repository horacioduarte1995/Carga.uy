package uy.carga.rest;

import jakarta.ejb.EJB;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import uy.carga.business.Actor;
import uy.carga.business.WaybillServiceBean;
import uy.carga.business.WaybillServiceLocal;
import uy.carga.business.dto.AddressSearch;
import uy.carga.business.dto.CreateWaybillRequest;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.CargoType;
import uy.carga.domain.Industry;
import uy.carga.domain.Locality;
import uy.carga.domain.Vehicle;
import uy.carga.domain.Waybill;
import uy.carga.mock.SessionUser;

/**
 * Guías de la empresa que está en la sesión. {@code AuthFilter} deja pública toda {@code /api},
 * así que la sesión se mira acá, igual que en los vehículos.
 */
@Path("/waybills")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class WaybillRestResource {

    @EJB
    private WaybillServiceLocal waybillService;

    @GET
    public Response list(@Context HttpServletRequest request) {
        SessionUser user = companyUser(request);
        if (user == null) {
            return denial(request);
        }
        try {
            return Response.ok(waybillService.listByCompany(actor(user))).build();
        } catch (AccessDeniedException e) {
            return error(403, e.getMessage());
        }
    }

    @GET
    @Path("/{id}")
    public Response get(@PathParam("id") Long id, @Context HttpServletRequest request) {
        SessionUser user = companyUser(request);
        if (user == null) {
            return denial(request);
        }
        try {
            return Response.ok(waybillService.get(actor(user), id)).build();
        } catch (AccessDeniedException e) {
            return error(403, e.getMessage());
        } catch (BusinessException e) {
            return error(404, e.getMessage());
        }
    }

    @POST
    public Response create(CreateWaybillRequest body, @Context HttpServletRequest request) {
        SessionUser user = companyUser(request);
        if (user == null) {
            return denial(request);
        }
        if (user.getName() == null || user.getName().isBlank()) {
            return error(400, "La sesion no tiene el nombre del usuario.");
        }
        try {
            Waybill waybill = waybillService.createWaybill(actor(user), user.getName(), body);
            return Response.status(Response.Status.CREATED).entity(waybill).build();
        } catch (AccessDeniedException e) {
            return error(403, e.getMessage());
        } catch (BusinessException e) {
            return error(400, e.getMessage());
        }
    }

    @POST
    @Path("/{id}/assignment")
    public Response assign(@PathParam("id") Long id, Map<String, Long> body, @Context HttpServletRequest request) {
        SessionUser user = companyUser(request);
        if (user == null) {
            return denial(request);
        }
        if (body == null || body.get("vehicleId") == null || body.get("driverId") == null) {
            return error(400, "Vehiculo y chofer son obligatorios.");
        }
        try {
            Waybill waybill = waybillService.assignVehicleAndDriver(
                    actor(user), id, body.get("vehicleId"), body.get("driverId"));
            return Response.ok(waybill).build();
        } catch (AccessDeniedException e) {
            return error(403, e.getMessage());
        } catch (BusinessException e) {
            return error(messageStatus(e), e.getMessage());
        }
    }

    @GET
    @Path("/catalogs/industries")
    public List<Industry> industries() {
        return waybillService.listIndustries();
    }

    @GET
    @Path("/catalogs/cargo-types")
    public List<CargoType> cargoTypes() {
        return waybillService.listCargoTypes();
    }

    // Para elegir origen y destino de la Guía
    @GET
    @Path("/catalogs/localities")
    public List<Locality> localities() {
        return waybillService.listLocalities();
    }

    /** Direcciones reales de Nominatim dentro de la localidad. La lista vacía es que no existe. */
    @GET
    @Path("/catalogs/addresses")
    public Response addresses(@QueryParam("locality") String locality, @QueryParam("q") String query,
            @Context HttpServletRequest request) {
        SessionUser user = companyUser(request);
        if (user == null) {
            return denial(request);
        }
        try {
            AddressSearch search = waybillService.searchAddresses(locality, query);
            if (!search.available()) {
                return error(503, WaybillServiceBean.MAP_DOWN);
            }
            return Response.ok(search.matches()).build();
        } catch (BusinessException e) {
            return error(400, e.getMessage());
        }
    }

    @GET
    @Path("/{id}/authorized-vehicles")
    public Response vehicles(@PathParam("id") Long id, @Context HttpServletRequest request) {
        SessionUser user = companyUser(request);
        if (user == null) {
            return denial(request);
        }
        try {
            List<Vehicle> list = waybillService.listAuthorizedVehicles(actor(user), id);
            return Response.ok(list).build();
        } catch (AccessDeniedException e) {
            return error(403, e.getMessage());
        } catch (BusinessException e) {
            return error(404, e.getMessage());
        }
    }

    @GET
    @Path("/catalogs/drivers")
    public Response drivers(@Context HttpServletRequest request) {
        SessionUser user = companyUser(request);
        if (user == null) {
            return denial(request);
        }
        try {
            return Response.ok(waybillService.listDrivers(actor(user))).build();
        } catch (AccessDeniedException e) {
            return error(403, e.getMessage());
        }
    }

    private static Actor actor(SessionUser user) {
        return InspectionIdentity.from(user);
    }

    /** Usuario con empresa, o null si hay que responder 401 o 403. */
    private static SessionUser companyUser(HttpServletRequest request) {
        SessionUser user = user(request);
        if (user == null || user.getCompanyId() == null) {
            return null;
        }
        return user;
    }

    private static Response denial(HttpServletRequest request) {
        if (user(request) == null) {
            return error(401, "Sesion requerida.");
        }
        return error(403, "No hay una empresa vinculada a la sesion.");
    }

    private static SessionUser user(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        }
        Object value = session.getAttribute(SessionUser.SESSION_KEY);
        return value instanceof SessionUser user ? user : null;
    }

    private static int messageStatus(BusinessException error) {
        return WaybillServiceBean.NOT_FOUND.equals(error.getMessage()) ? 404 : 400;
    }

    private static Response error(int status, String message) {
        Map<String, String> body = new HashMap<>();
        body.put("error", message);
        return Response.status(status).entity(body).build();
    }
}
