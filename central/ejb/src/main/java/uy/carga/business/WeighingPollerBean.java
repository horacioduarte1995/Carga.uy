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
 * Pide los pesajes de los viajes en curso y los deja guardados para el listado del funcionario.
 * Por defecto cada 300 segundos, que es el período que nombra el SAD. Se cambia con
 * WEIGHING_POLL_SECONDS. No abre casos: eso sigue haciéndose cuando el viaje termina.
 */
@Singleton
@Startup
public class WeighingPollerBean {

    static final String INTERVAL_ENV = "WEIGHING_POLL_SECONDS";
    static final Duration DEFAULT_INTERVAL = Duration.ofSeconds(300);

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
    void poll() {
        weighings.pollInProgress();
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
