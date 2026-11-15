package uy.carga.rest;

import jakarta.ejb.EJB;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import uy.carga.business.TripEventServiceLocal;
import uy.carga.domain.Driver;
import uy.carga.domain.UserRole;
import uy.carga.domain.Waybill;
import uy.carga.mock.SessionUser;
import uy.carga.persistence.CatalogDaoLocal;

/** Viajes asignados al chofer de la sesión web. El celular sigue usando el token en /api/v1/mobile. */
@Path("/driver/trips")
@Produces(MediaType.APPLICATION_JSON)
public class DriverTripsResource {

    @EJB
    private CatalogDaoLocal catalog;

    @EJB
    private TripEventServiceLocal trips;

    @GET
    public Response list(@Context HttpServletRequest request) {
        SessionUser user = user(request);
        if (user == null) {
            return error(401, "Sesion requerida.");
        }
        if (!UserRole.DRIVER.name().equals(user.getRole())) {
            return error(403, "Solo un chofer puede ver sus viajes.");
        }
        Driver driver = user.getNationalId() == null ? null : catalog.findDriverByNationalId(user.getNationalId());
        if (driver == null) {
            return Response.ok(List.of()).build();
        }
        List<DriverTripView> views = trips.listAssigned(driver.getId()).stream().map(DriverTripsResource::view).toList();
        return Response.ok(views).build();
    }

    private static DriverTripView view(Waybill waybill) {
        return new DriverTripView(
                waybill.getId(),
                waybill.getTripDate().toString(),
                waybill.getOrigin(),
                waybill.getDestination(),
                waybill.getIndustry().getName(),
                waybill.getCargoType().getName(),
                waybill.getVolume().doubleValue(),
                waybill.getStatus().name(),
                waybill.getVehicle() == null ? null : waybill.getVehicle().getLicensePlate());
    }

    private static SessionUser user(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        }
        Object value = session.getAttribute(SessionUser.SESSION_KEY);
        return value instanceof SessionUser found ? found : null;
    }

    private static Response error(int status, String message) {
        Map<String, String> body = new HashMap<>();
        body.put("error", message);
        return Response.status(status).entity(body).build();
    }

    public record DriverTripView(
            long id,
            String tripDate,
            String origin,
            String destination,
            String industry,
            String cargoType,
            double volume,
            String status,
            String licensePlate) {
    }
}
