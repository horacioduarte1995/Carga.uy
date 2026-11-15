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
 * Authorization code contra Keycloak. No usa PKCE: el cliente es confidencial y se autentica
 * con client_secret.
 *
 * gub.uy pedía además {@code acr_values=urn:iduruguay:nid:0}. Quedó afuera porque Keycloak
 * no publica ese nivel de autenticación.
 */
public final class GubuyClient {

    private static final Logger LOG = Logger.getLogger(GubuyClient.class.getName());

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .build();

    public String authorizationUrl(String state, String redirectUri, String browserHost) {
        return GubuyConfig.authorizeEndpoint(browserHost)
                + "?response_type=code"
                + "&client_id=" + enc(GubuyConfig.clientId())
                + "&redirect_uri=" + enc(redirectUri)
                + "&scope=" + enc(GubuyConfig.scope())
                + "&state=" + enc(state);
        // gub.uy: + "&acr_values=" + enc("urn:iduruguay:nid:0");
    }

    public Token exchangeCode(String code, String redirectUri) throws GubuyException {
        Map<String, String> form = new LinkedHashMap<>();
        form.put("grant_type", "authorization_code");
        form.put("code", code);
        form.put("redirect_uri", redirectUri);
        form.put("client_id", GubuyConfig.clientId());
        form.put("client_secret", GubuyConfig.clientSecret());
        JsonObject json = post(GubuyConfig.tokenEndpoint(), form);
        String accessToken = text(json, "access_token");
        String idToken = text(json, "id_token");
        if (accessToken == null || idToken == null) {
            throw new GubuyException("Keycloak no devolvio los tokens.");
        }
        return new Token(accessToken, idToken);
    }

    public JsonObject validateIdToken(String idToken) throws GubuyException {
        JsonObject jwks = get(GubuyConfig.jwksEndpoint());
        return JwtValidator.validate(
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
        return send(request);
    }

    private JsonObject post(String url, Map<String, String> form) throws GubuyException {
        String body = form.entrySet().stream()
                .map(field -> enc(field.getKey()) + "=" + enc(field.getValue()))
                .reduce((a, b) -> a + "&" + b)
                .orElse("");
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(20))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return send(request);
    }

    private JsonObject get(String url) throws GubuyException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(20))
                .header("Accept", "application/json")
                .GET()
                .build();
        return send(request);
    }

    private JsonObject send(HttpRequest request) throws GubuyException {
        try {
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            JsonObject json = parse(response.body());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                String error = text(json, "error_description");
                if (error == null) {
                    error = text(json, "error");
                }
                if (error == null) {
                    error = "respuesta " + response.statusCode();
                }
                throw new GubuyException("Keycloak rechazo la solicitud (" + error + ").");
            }
            return json;
        } catch (IOException ex) {
            LOG.log(Level.WARNING, "Network error talking to Keycloak", ex);
            throw new GubuyException("No se pudo contactar a Keycloak.");
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new GubuyException("No se pudo contactar a Keycloak.");
        }
    }

    private static JsonObject parse(String body) throws GubuyException {
        if (body == null || body.isBlank()) {
            return Json.createObjectBuilder().build();
        }
        try (JsonReader reader = Json.createReader(new StringReader(body))) {
            return reader.readObject();
        } catch (RuntimeException ex) {
            throw new GubuyException("Keycloak devolvio una respuesta que no se pudo leer.");
        }
    }

    private static String text(JsonObject json, String key) {
        if (json == null || !json.containsKey(key) || json.isNull(key)) {
            return null;
        }
        try {
            String value = json.getString(key).trim();
            return value.isEmpty() ? null : value;
        } catch (ClassCastException ex) {
            return null;
        }
    }

    private static String enc(String value) {
        return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8).replace("+", "%20");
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
