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
import java.time.Instant;
import java.time.LocalDate;

/**
 * Le pide los pesajes al nodo de balanzas cada tanto (CUC-02, exceso de carga). Balanzas es
 * request-response (letra, Integración con el Sistema de Balanzas): no avisa cuando hay un pesaje
 * nuevo, así que el central pregunta.
 *
 * Por defecto cada 5 minutos. Se cambia con WEIGHING_POLL_INTERVAL_SECONDS, por ejemplo a 15
 * para una demo.
 */
@Singleton
@Startup
public class WeighingPollerBean {

    static final String INTERVAL_ENV = "WEIGHING_POLL_INTERVAL_SECONDS";
    static final Duration DEFAULT_INTERVAL = Duration.ofMinutes(5);

    @Inject
    private WeighingInspector inspector;

    // Un timer armado al arrancar y no @Schedule: los valores de una anotación quedan fijos al compilar
    @Resource
    private TimerService timers;

    private Duration interval;

    @PostConstruct
    void start() {
        interval = interval(System.getenv(INTERVAL_ENV));
        // La primera vuelta espera un intervalo, para que el central termine de arrancar. Sin
        // persistir: después de un reinicio, la próxima vuelta pide igual todos los pesajes del día
        timers.createIntervalTimer(interval.toMillis(), interval.toMillis(), new TimerConfig(null, false));
    }

    // Sin transacción mientras se espera al nodo: cada caso se abre en la suya (CaseOpener)
    @Timeout
    @TransactionAttribute(TransactionAttributeType.NOT_SUPPORTED)
    void poll() {
        for (LocalDate day : WeighingInspector.daysToCheck(Instant.now(), interval)) {
            inspector.check(day);
        }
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
            // cae al error de abajo
        }
        throw new IllegalStateException(INTERVAL_ENV + " must be a number of seconds greater than 0, not '" + value + "'");
    }
}
