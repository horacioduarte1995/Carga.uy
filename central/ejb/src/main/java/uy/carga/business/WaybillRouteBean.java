package uy.carga.business;

import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import java.util.logging.Logger;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.Locality;
import uy.carga.domain.Vehicle;
import uy.carga.domain.Waybill;
import uy.carga.integration.route.PlaceGeocoder;
import uy.carga.integration.route.PlannedRouteClient;
import uy.carga.persistence.WaybillDaoLocal;

/**
 * Geocodifica al crear la Guía. La ruta prevista la pide el reintento, no la confirmación de la
 * asignación: GraphHopper es externo (RNF-03) y esa llamada no puede trabar al usuario.
 */
@Stateless
public class WaybillRouteBean {

    static final String NOMINATIM_DOWN = "Nominatim no respondió. La ruta se calculará cuando vuelva a estar disponible.";
    static final String NOMINATIM_MISS = "Nominatim no encontró el origen o el destino. Se usaron las coordenadas del catálogo.";
    static final String ROUTE_DOWN = "GraphHopper no pudo calcular la ruta con el peso del vehículo. Se reintentará.";

    private static final Logger LOG = Logger.getLogger(WaybillRouteBean.class.getName());

    @EJB
    private PlaceGeocoder geocoder;

    @EJB
    private PlannedRouteClient routes;

    @EJB
    private WaybillDaoLocal waybillDao;

    /** Reintento: si la calle no existe, sigue valiendo el centro de la localidad. */
    public void geocode(Waybill waybill) {
        try {
            resolve(waybill, false);
        } catch (BusinessException ex) {
            LOG.warning("geocodificación: " + ex.getMessage());
        }
    }

    /** Alta: una dirección escrita tiene que existir en el mapa. Si Nominatim no responde, la Guía se crea igual. */
    public void geocodeForCreate(Waybill waybill) throws BusinessException {
        resolve(waybill, true);
    }

    private void resolve(Waybill waybill, boolean addressRequired) throws BusinessException {
        Place origin = place(waybill, waybill.getOriginLocality(), true, addressRequired);
        Place destination = place(waybill, waybill.getDestinationLocality(), false, addressRequired);
        if (origin == Place.DOWN || destination == Place.DOWN) {
            waybill.setRouteNotice(NOMINATIM_DOWN);
        } else if (origin == Place.CATALOG || destination == Place.CATALOG) {
            waybill.setRouteNotice(NOMINATIM_MISS);
        }
    }

    private Place place(Waybill waybill, Locality locality, boolean origin, boolean addressRequired)
            throws BusinessException {
        if (locality == null) {
            return Place.READY;
        }
        if (origin && waybill.getOriginLatitude() != null) {
            return Place.READY;
        }
        if (!origin && waybill.getDestinationLatitude() != null) {
            return Place.READY;
        }
        String address = origin ? waybill.getOriginAddress() : waybill.getDestinationAddress();
        PlaceGeocoder.Outcome outcome = geocoder.locate(address, locality.getName(), locality.getDepartment());
        if (outcome.status() == PlaceGeocoder.Status.FOUND) {
            setPoint(waybill, origin, outcome.latitude(), outcome.longitude());
            return Place.READY;
        }
        if (outcome.status() == PlaceGeocoder.Status.NOT_FOUND) {
            if (addressRequired && address != null && !address.isBlank()) {
                throw new BusinessException("No encontramos esa dirección de "
                        + (origin ? "origen" : "destino") + " en " + locality.getName() + ".");
            }
            setPoint(waybill, origin, locality.getLatitude(), locality.getLongitude());
            return Place.CATALOG;
        }
        return Place.DOWN;
    }

    private enum Place { READY, CATALOG, DOWN }

    private static void setPoint(Waybill waybill, boolean origin, double latitude, double longitude) {
        if (origin) {
            waybill.setOriginLatitude(latitude);
            waybill.setOriginLongitude(longitude);
        } else {
            waybill.setDestinationLatitude(latitude);
            waybill.setDestinationLongitude(longitude);
        }
    }

    /** La ruta por peso recién existe cuando hay vehículo. Sin coordenadas, queda para después. */
    public void plan(Waybill waybill) {
        if (waybill.getVehicle() == null) {
            return;
        }
        if (waybill.getOriginLatitude() == null || waybill.getDestinationLatitude() == null) {
            if (waybill.getRouteNotice() == null) {
                waybill.setRouteNotice(NOMINATIM_DOWN);
            }
            return;
        }
        if (waybill.getPlannedRoute() != null) {
            return;
        }
        double weightKg = weightKg(waybill.getVehicle(), waybill);
        try {
            routes.route(waybill.getOriginLatitude(), waybill.getOriginLongitude(),
                            waybill.getDestinationLatitude(), waybill.getDestinationLongitude(), weightKg)
                    .ifPresentOrElse(line -> {
                        waybill.setPlannedRoute(line);
                        waybill.setRouteNotice(null);
                    }, () -> waybill.setRouteNotice(ROUTE_DOWN));
        } catch (RuntimeException ex) {
            LOG.warning("ruta prevista: " + ex.getMessage());
            waybill.setRouteNotice(ROUTE_DOWN);
        }
    }

    /** Tara más la carga de la Guía, ambas guardadas en kilos. La pantalla las pide en toneladas. */
    public static double weightKg(Vehicle vehicle, Waybill waybill) {
        double tare = vehicle.getTareWeightKg() == null ? 0 : vehicle.getTareWeightKg();
        double cargo = waybill.getVolume() == null ? 0 : waybill.getVolume().doubleValue();
        return tare + cargo;
    }

    public void retryPending() {
        for (Waybill waybill : waybillDao.pendingGeocodes()) {
            retryOne(waybill);
        }
        for (Waybill waybill : waybillDao.pendingRoutes()) {
            retryOne(waybill);
        }
        LOG.fine("reintento de geocodificación y ruta prevista");
    }

    /** Una Guía que falla no frena a las demás ni revierte las que ya se guardaron. */
    private void retryOne(Waybill waybill) {
        try {
            geocode(waybill);
            plan(waybill);
            waybillDao.update(waybill);
        } catch (RuntimeException ex) {
            LOG.warning("reintento de guía " + waybill.getId() + ": " + ex.getMessage());
        }
    }
}
