package uy.carga.integration.weighing;

import java.net.URI;
import java.time.Duration;

/**
 * Dónde está el nodo de balanzas y con qué clave se le habla. Si el administrador cargó
 * nodos, se usa la balanza habilitada; si no hay ninguna, valen las variables de entorno.
 *
 * requestTimeout es un tope del cliente HTTP por si acaso: el timeout que manda es el de
 * WeighingGateway (30 s). Este tiene que ser más largo, si no el cliente corta antes.
 */
public record WeighingNodeSettings(URI baseUrl, String apiKey, Duration requestTimeout) {

    public boolean hasApiKey() {
        return apiKey != null && !apiKey.isBlank();
    }
}
