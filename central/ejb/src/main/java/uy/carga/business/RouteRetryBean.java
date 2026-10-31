package uy.carga.business;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.Resource;
import jakarta.ejb.EJB;
import jakarta.ejb.Singleton;
import jakarta.ejb.Startup;
import jakarta.ejb.Timeout;
import jakarta.ejb.TimerConfig;
import jakarta.ejb.TimerService;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;

import java.time.Duration;

/**
 * Vuelve a pedir a Nominatim y a GraphHopper las Guías que quedaron sin coordenadas o sin ruta
 * (RNF-03). Por defecto cada minuto. Se cambia con ROUTE_PLAN_RETRY_SECONDS.
 */
@Singleton
@Startup
public class RouteRetryBean {

    static final String INTERVAL_ENV = "ROUTE_PLAN_RETRY_SECONDS";
    static final Duration DEFAULT_INTERVAL = Duration.ofMinutes(1);

    @EJB
    private WaybillRouteBean routes;

    @Resource
    private TimerService timers;

    @PostConstruct
    void start() {
        Duration interval = interval(System.getenv(INTERVAL_ENV));
        timers.createIntervalTimer(interval.toMillis(), interval.toMillis(), new TimerConfig(null, false));
    }

    @Timeout
    @TransactionAttribute(TransactionAttributeType.NOT_SUPPORTED)
    void retry() {
        routes.retryPending();
    }

    static Duration interval(String value) {
        if (value == null || value.isBlank()) {
            return DEFAULT_INTERVAL;
        }
        try {
            long seconds = Long.parseLong(value.trim());
            if (seconds > 0) {
                return Duration.ofSeconds(seconds);
            }
        } catch (NumberFormatException e) {
            return DEFAULT_INTERVAL;
        }
        return DEFAULT_INTERVAL;
    }
}
