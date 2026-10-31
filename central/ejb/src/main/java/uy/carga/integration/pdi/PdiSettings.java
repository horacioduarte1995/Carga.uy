package uy.carga.integration.pdi;

import java.net.URI;
import java.time.Duration;

/** Dónde está el simulador de la PDI. En el servidor sale de PDI_URL; en las pruebas se arma a mano. */
public record PdiSettings(URI url, Duration requestTimeout) {
}
