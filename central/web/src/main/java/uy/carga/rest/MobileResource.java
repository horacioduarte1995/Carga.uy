package uy.carga.rest;

import jakarta.ejb.EJB;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.LineString;
import uy.carga.business.DriverAccessServiceLocal;
import uy.carga.business.TripEventOutcome;
import uy.carga.business.TripEventServiceLocal;
import uy.carga.business.dto.TripEventCommand;
import uy.carga.business.exception.ForbiddenException;
import uy.carga.business.exception.PhotoException;
import uy.carga.business.exception.TripSyncException;
import uy.carga.business.exception.UnauthorizedException;
import uy.carga.domain.Driver;
import uy.carga.domain.TripEventType;
import uy.carga.domain.Waybill;

@Path("/v1/mobile")
@Produces(MediaType.APPLICATION_JSON)
public class MobileResource {

    private static final int MAX_PHOTO_BYTES = 5 * 1024 * 1024;

    @EJB
    private DriverAccessServiceLocal access;

    @EJB
    private TripEventServiceLocal trips;

    @GET
    @Path("/trips/assigned")
    public List<AssignedTripBody> assigned(@HeaderParam("Authorization") String authorization) {
        Driver driver = driver(authorization);
        return trips.listAssigned(driver.getId()).stream().map(MobileResource::assigned).toList();
    }

    @POST
    @Path("/trip-events")
    @Consumes(MediaType.APPLICATION_JSON)
    public TripEventBatchResultBody sync(@HeaderParam("Authorization") String authorization, TripEventBatchBody batch) {
        Driver driver = driver(authorization);
        List<TripEventCommand> commands = new ArrayList<>();
        if (batch != null && batch.events != null) {
            for (TripEventBody event : batch.events) {
                commands.add(command(event));
            }
        }
        try {
            List<TripEventResultBody> results = new ArrayList<>();
            for (TripEventOutcome outcome : trips.sync(driver.getId(), commands)) {
                results.add(new TripEventResultBody(outcome.eventId(), outcome.result().name(), outcome.reason()));
            }
            return new TripEventBatchResultBody(results);
        } catch (TripSyncException ex) {
            throw error(ex.getStatus(), ex.getMessage());
        }
    }

    @PUT
    @Path("/trip-events/{eventId}/photo")
    @Consumes("image/jpeg")
    public Response photo(
            @HeaderParam("Authorization") String authorization,
            @PathParam("eventId") String eventId,
            InputStream body) {
        Driver driver = driver(authorization);
        try {
            trips.savePhoto(driver.getId(), eventId, read(body));
            return Response.noContent().build();
        } catch (PhotoException ex) {
            throw error(ex.getStatus(), ex.getMessage());
        }
    }

    private Driver driver(String authorization) {
        if (authorization == null || !authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
            throw error(401, "Falta el token.");
        }
        try {
            return access.authenticate(authorization.substring(7).trim());
        } catch (UnauthorizedException ex) {
            throw error(401, ex.getMessage());
        } catch (ForbiddenException ex) {
            throw error(403, ex.getMessage());
        }
    }

    private static byte[] read(InputStream body) {
        try {
            byte[] data = body.readNBytes(MAX_PHOTO_BYTES + 1);
            if (data.length > MAX_PHOTO_BYTES) {
                throw error(413, "La foto supera los 5 MB.");
            }
            return data;
        } catch (IOException ex) {
            throw error(400, "No se pudo leer la foto.");
        }
    }

    private static TripEventCommand command(TripEventBody event) {
        if (event == null) {
            return null;
        }
        return new TripEventCommand(
                event.id,
                event.tripId,
                event.driverId,
                event.knownTripVersion,
                event.type,
                occurredAt(event.occurredAt),
                event.coordinates == null ? null : event.coordinates.latitude,
                event.coordinates == null ? null : event.coordinates.longitude,
                event.description,
                Boolean.TRUE.equals(event.hasPhoto));
    }

    private static Instant occurredAt(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return OffsetDateTime.parse(value).toInstant();
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    private static AssignedTripBody assigned(Waybill waybill) {
        return new AssignedTripBody(
                waybill.getId(),
                waybill.getVersion(),
                waybill.getStatus().name(),
                waybill.getDriver().getId(),
                waybill.getTripDate().toString(),
                waybill.getOrigin(),
                waybill.getDestination(),
                waybill.getIndustry().getName(),
                waybill.getCargoType().getName(),
                waybill.getVolume().doubleValue(),
                vehicleBody(waybill),
                plannedRouteGeoJson(waybill.getPlannedRoute()),
                blankToNull(waybill.getDriver().getName()),
                blankToNull(waybill.getOriginAddress()),
                blankToNull(waybill.getDestinationAddress()));
    }

    /** La misma línea que ve el funcionario. Null si GraphHopper todavía no la calculó. */
    static String plannedRouteGeoJson(LineString line) {
        if (line == null || line.getNumPoints() < 2) {
            return null;
        }
        StringBuilder json = new StringBuilder("{\"type\":\"LineString\",\"coordinates\":[");
        Coordinate[] coordinates = line.getCoordinates();
        for (int i = 0; i < coordinates.length; i++) {
            if (i > 0) {
                json.append(',');
            }
            json.append('[').append(coordinates[i].getX()).append(',').append(coordinates[i].getY()).append(']');
        }
        return json.append("]}").toString();
    }

    private static VehicleBody vehicleBody(Waybill waybill) {
        if (waybill.getVehicle() == null) {
            return new VehicleBody(null, null);
        }
        Double capacity = waybill.getVehicle().getLoadCapacityKg();
        if (capacity != null && capacity <= 0) {
            capacity = null;
        }
        return new VehicleBody(waybill.getVehicle().getLicensePlate(), capacity);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private static WebApplicationException error(int status, String message) {
        return new WebApplicationException(Response.status(status).entity(new ErrorBody(message)).build());
    }

    public static class TripEventBatchBody {
        public List<TripEventBody> events;
    }

    public static class TripEventBody {
        public String id;
        public Long tripId;
        public Long driverId;
        public Integer knownTripVersion;
        public TripEventType type;
        public String occurredAt;
        public CoordinatesBody coordinates;
        public String description;
        public Boolean hasPhoto;
    }

    public static class CoordinatesBody {
        public Double latitude;
        public Double longitude;
    }

    public record AssignedTripBody(
            long tripId,
            int version,
            String status,
            long driverId,
            String scheduledDate,
            String origin,
            String destination,
            String clientIndustry,
            String cargoType,
            double cargoVolume,
            VehicleBody vehicle,
            String plannedRoute,
            String driverName,
            String originAddress,
            String destinationAddress) {
    }

    public record VehicleBody(String licensePlate, Double loadCapacityKg) {
    }

    public record TripEventBatchResultBody(List<TripEventResultBody> results) {
    }

    public record TripEventResultBody(String eventId, String result, String reason) {
    }

    public record ErrorBody(String error) {
    }
}
