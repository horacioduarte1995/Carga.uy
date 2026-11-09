package uy.carga.business;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.Resource;
import jakarta.ejb.Singleton;
import jakarta.ejb.Startup;
import jakarta.ejb.Timeout;
import jakarta.ejb.TimerConfig;
import jakarta.ejb.TimerService;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.inject.Inject;

import java.time.Duration;

/**
 * Vuelve a pedir los pesajes de los viajes que terminaron con Balanzas caída (AD-06).
 * Por defecto cada minuto. Se cambia con WEIGHING_RETRY_SECONDS.
 */
@Singleton
@Startup
public class WeighingRetryBean {

    static final String INTERVAL_ENV = "WEIGHING_RETRY_SECONDS";
    static final Duration DEFAULT_INTERVAL = Duration.ofMinutes(1);

    @Inject
    private WeighingInspector weighings;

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
        weighings.retryPending();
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
