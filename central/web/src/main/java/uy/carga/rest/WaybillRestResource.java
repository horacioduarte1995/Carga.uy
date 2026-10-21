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
import uy.carga.business.WaybillServiceLocal;
import uy.carga.business.dto.CreateWaybillRequest;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.Driver;
import uy.carga.domain.Waybill;
import uy.carga.domain.Industry;
import uy.carga.domain.CargoType;
import uy.carga.domain.Vehicle;

@Path("/waybills")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class WaybillRestResource {

    /** Empresa mock hasta integrar gub.uy / JWT. */
    private static final Long MOCK_COMPANY_ID = 1L;
    private static final String MOCK_USER = "Ciudadano Demo";

    @EJB
    private WaybillServiceLocal waybillService;

    @GET
    public List<Waybill> list() {
        return waybillService.listByCompany(MOCK_COMPANY_ID);
    }

    @GET
    @Path("/{id}")
    public Response get(@PathParam("id") Long id) {
        try {
            return Response.ok(waybillService.get(id)).build();
        } catch (BusinessException e) {
            return error(404, e.getMessage());
        }
    }

    @POST
    public Response create(CreateWaybillRequest request) {
        try {
            Waybill waybill = waybillService.createWaybill(MOCK_COMPANY_ID, MOCK_USER, request);
            return Response.status(Response.Status.CREATED).entity(waybill).build();
        } catch (BusinessException e) {
            return error(400, e.getMessage());
        }
    }

    @POST
    @Path("/{id}/assignment")
    public Response assign(@PathParam("id") Long id, Map<String, Long> body) {
        try {
            Waybill waybill = waybillService.assignVehicleAndDriver(id, body.get("vehicleId"), body.get("driverId"));
            return Response.ok(waybill).build();
        } catch (BusinessException e) {
            return error(400, e.getMessage());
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

    @GET
    @Path("/{id}/authorized-vehicles")
    public Response vehicles(@PathParam("id") Long id) {
        try {
            List<Vehicle> list = waybillService.listAuthorizedVehicles(MOCK_COMPANY_ID, id);
            return Response.ok(list).build();
        } catch (BusinessException e) {
            return error(400, e.getMessage());
        }
    }

    @GET
    @Path("/catalogs/drivers")
    public List<Driver> drivers(@QueryParam("companyId") Long companyId) {
        return waybillService.listDrivers(companyId != null ? companyId : MOCK_COMPANY_ID);
    }

    private Response error(int status, String message) {
        Map<String, String> body = new HashMap<>();
        body.put("error", message);
        return Response.status(status).entity(body).build();
    }
}
