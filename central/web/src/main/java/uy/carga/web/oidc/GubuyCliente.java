package uy.carga.web.oidc;

import jakarta.json.Json;
import jakarta.json.JsonObject;
import jakarta.json.JsonReader;
import java.io.IOException;
import java.io.StringReader;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Cliente minimo del authorization code de ID Uruguay.
 * No usa PKCE: el cliente es confidencial y se autentica con client_secret.
 */
public final class GubuyCliente {

    private static final Logger LOG = Logger.getLogger(GubuyCliente.class.getName());

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .build();

    public String urlAutorizacion(String state) {
        return GubuyConfig.authorizeEndpoint()
                + "?response_type=code"
                + "&client_id=" + enc(GubuyConfig.clientId())
                + "&redirect_uri=" + enc(GubuyConfig.redirectUri())
                + "&scope=" + enc(GubuyConfig.scope())
                + "&state=" + enc(state)
                + "&acr_values=" + enc("urn:iduruguay:nid:0");
    }

    public Token canjear(String code) throws GubuyException {
        Map<String, String> form = new LinkedHashMap<>();
        form.put("grant_type", "authorization_code");
        form.put("code", code);
        form.put("redirect_uri", GubuyConfig.redirectUri());
        form.put("client_id", GubuyConfig.clientId());
        form.put("client_secret", GubuyConfig.clientSecret());
        JsonObject json = post(GubuyConfig.tokenEndpoint(), form);
        String accessToken = texto(json, "access_token");
        String idToken = texto(json, "id_token");
        if (accessToken == null || idToken == null) {
            throw new GubuyException("gub.uy no devolvio los tokens.");
        }
        return new Token(accessToken, idToken);
    }

    public JsonObject validarIdToken(String idToken) throws GubuyException {
        JsonObject jwks = get(GubuyConfig.jwksEndpoint());
        return JwtValidator.validar(
                idToken,
                GubuyConfig.issuer(),
                GubuyConfig.clientId(),
                GubuyConfig.clientSecret(),
                jwks);
    }

    public JsonObject userinfo(String accessToken) throws GubuyException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(GubuyConfig.userinfoEndpoint()))
                .timeout(Duration.ofSeconds(20))
                .header("Authorization", "Bearer " + accessToken)
                .header("Accept", "application/json")
                .GET()
                .build();
        return enviar(request);
    }

    private JsonObject post(String url, Map<String, String> form) throws GubuyException {
        String body = form.entrySet().stream()
                .map(campo -> enc(campo.getKey()) + "=" + enc(campo.getValue()))
                .reduce((a, b) -> a + "&" + b)
                .orElse("");
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(20))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return enviar(request);
    }

    private JsonObject get(String url) throws GubuyException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(20))
                .header("Accept", "application/json")
                .GET()
                .build();
        return enviar(request);
    }

    private JsonObject enviar(HttpRequest request) throws GubuyException {
        try {
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            JsonObject json = parse(response.body());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                String error = texto(json, "error_description");
                if (error == null) {
                    error = texto(json, "error");
                }
                if (error == null) {
                    error = "respuesta " + response.statusCode();
                }
                throw new GubuyException("gub.uy rechazo la solicitud (" + error + ").");
            }
            return json;
        } catch (IOException ex) {
            LOG.log(Level.WARNING, "Error de red contra gub.uy", ex);
            throw new GubuyException("No se pudo contactar a gub.uy.");
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new GubuyException("No se pudo contactar a gub.uy.");
        }
    }

    private static JsonObject parse(String body) throws GubuyException {
        if (body == null || body.isBlank()) {
            return Json.createObjectBuilder().build();
        }
        try (JsonReader reader = Json.createReader(new StringReader(body))) {
            return reader.readObject();
        } catch (RuntimeException ex) {
            throw new GubuyException("gub.uy devolvio una respuesta que no se pudo leer.");
        }
    }

    private static String texto(JsonObject json, String clave) {
        if (json == null || !json.containsKey(clave) || json.isNull(clave)) {
            return null;
        }
        try {
            String valor = json.getString(clave).trim();
            return valor.isEmpty() ? null : valor;
        } catch (ClassCastException ex) {
            return null;
        }
    }

    private static String enc(String valor) {
        return URLEncoder.encode(valor == null ? "" : valor, StandardCharsets.UTF_8).replace("+", "%20");
    }

    public static final class Token {
        private final String accessToken;
        private final String idToken;

        private Token(String accessToken, String idToken) {
            this.accessToken = accessToken;
            this.idToken = idToken;
        }

        public String accessToken() {
            return accessToken;
        }

        public String idToken() {
            return idToken;
        }
    }
}
