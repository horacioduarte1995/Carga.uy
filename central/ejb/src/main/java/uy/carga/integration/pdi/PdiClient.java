package uy.carga.integration.pdi;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * Un intento contra el servicio SOAP de la DNIC. El timeout, los reintentos y el circuito
 * los agrega {@link PdiGateway}.
 */
@ApplicationScoped
public class PdiClient {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(1);

    private PdiSettings settings;
    private HttpClient http;

    protected PdiClient() {
    }

    @Inject
    public PdiClient(PdiSettings settings) {
        this.settings = settings;
        this.http = HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build();
    }

    public PdiLookup fetch(String nationalId) {
        HttpRequest request = HttpRequest.newBuilder(settings.url())
                .timeout(settings.requestTimeout())
                .header("Content-Type", "text/xml; charset=utf-8")
                .header("SOAPAction", "\"" + DnicMessages.ACTION + "\"")
                .POST(HttpRequest.BodyPublishers.ofString(DnicMessages.request(nationalId, settings.url().toString())))
                .build();
        try {
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new PdiUnavailableException("la PDI respondió " + response.statusCode());
            }
            return DnicMessages.parse(response.body());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new PdiUnavailableException("consulta interrumpida", e);
        } catch (IOException e) {
            throw new PdiUnavailableException("la PDI no respondió", e);
        }
    }
}
