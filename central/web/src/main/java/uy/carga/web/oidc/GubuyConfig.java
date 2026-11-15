package uy.carga.web.oidc;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Cliente OIDC activo: Keycloak, realm {@code carga}. El secreto de desarrollo entra por
 * variable de entorno y, si no está, usa el del realm importado.
 *
 * gub.uy queda comentado: el ambiente de prueba responde invalid_client. Para volver,
 * descomentar el bloque de abajo y los {@code GUBUY_*} del compose, y comentar Keycloak.
 *
 * <pre>
 * private static final String ISSUER = "https://auth-testing.iduruguay.gub.uy/oidc/v1";
 * public static String issuer() { return env("GUBUY_ISSUER", ISSUER); }
 * public static String clientId() { return env("GUBUY_CLIENT_ID", "890192"); }
 * public static String clientSecret() { return env("GUBUY_CLIENT_SECRET", ""); }
 * </pre>
 *
 * {@code KEYCLOAK_ISSUER} es la dirección que abre el navegador.
 * {@code KEYCLOAK_INTERNAL_URL} es la que usa el central dentro de Docker (el token y el JWKS).
 * {@code KEYCLOAK_REDIRECT_URI} es la vuelta registrada y queda en el central, sin path.
 */
public final class GubuyConfig {

    private static final String FRONT = "http://localhost:5173";

    private static final String ISSUER = "http://localhost:8180/realms/carga";

    private static final String CLIENT_ID = "carga-central";

    private static final String CLIENT_SECRET = "carga-dev-secret";

    private GubuyConfig() {
    }

    public static String issuer() {
        return env("KEYCLOAK_ISSUER", ISSUER);
    }

    /** Base para token, userinfo y JWKS. En el compose es {@code http://keycloak:8080/realms/carga}. */
    public static String backchannel() {
        return stripTrailingSlash(env("KEYCLOAK_INTERNAL_URL", issuer()));
    }

    public static String clientId() {
        return env("KEYCLOAK_CLIENT_ID", CLIENT_ID);
    }

    public static String clientSecret() {
        return env("KEYCLOAK_CLIENT_SECRET", CLIENT_SECRET);
    }

    public static boolean secretConfigured() {
        return !clientSecret().isBlank();
    }

    public static String redirectUri() {
        return env("KEYCLOAK_REDIRECT_URI", "http://localhost:8080");
        // gub.uy: return env("GUBUY_REDIRECT_URI", "http://localhost:8080");
    }

    /** Después de Keycloak, el navegador vuelve al inicio del front. */
    public static String logoutRedirectUri() {
        return frontUrl() + "/";
    }

    /** Origen del front, sin barra final. */
    public static String frontUrl() {
        return stripTrailingSlash(env("KEYCLOAK_FRONT_URL", env("GUBUY_FRONT_URL", FRONT)));
    }

    /** Pantalla del front según el inicio que hoy usa el JSP. */
    public static String frontReturn(String home) {
        return frontReturn(frontUrl(), home);
    }

    static String frontReturn(String base, String home) {
        String origin = stripTrailingSlash(base);
        if ("/official".equals(home)) {
            return origin + "/#/ruta";
        }
        if ("/waybills".equals(home)) {
            return origin + "/#/vehiculos";
        }
        return origin + "/";
    }

    public static String frontError(String message) {
        return frontError(frontUrl(), message);
    }

    static String frontError(String base, String message) {
        String text = message == null ? "" : message;
        return stripTrailingSlash(base) + "/?error=" + URLEncoder.encode(text, StandardCharsets.UTF_8);
    }

    private static String stripTrailingSlash(String value) {
        String url = value == null ? "" : value.trim();
        while (url.endsWith("/")) {
            url = url.substring(0, url.length() - 1);
        }
        return url.isEmpty() ? FRONT : url;
    }

    /** URL de login que abre el navegador. En el emulador Android el host es 10.0.2.2. */
    public static String authorizeEndpoint(String browserHost) {
        String endpoint = issuer() + "/protocol/openid-connect/auth";
        // gub.uy: return issuer() + "/authorize";
        if ("10.0.2.2".equals(browserHost)) {
            return endpoint.replace("://localhost", "://10.0.2.2").replace("://127.0.0.1", "://10.0.2.2");
        }
        return endpoint;
    }

    public static String tokenEndpoint() {
        return backchannel() + "/protocol/openid-connect/token";
        // gub.uy: return issuer() + "/token";
    }

    public static String userinfoEndpoint() {
        return backchannel() + "/protocol/openid-connect/userinfo";
        // gub.uy: return issuer() + "/userinfo";
    }

    public static String jwksEndpoint() {
        return backchannel() + "/protocol/openid-connect/certs";
        // gub.uy: return issuer() + "/jwks";
    }

    public static String logoutEndpoint() {
        return issuer() + "/protocol/openid-connect/logout";
        // gub.uy: return issuer() + "/logout";
    }

    public static String scope() {
        return "openid profile email";
        // gub.uy: return "openid personal_info email document";
    }

    private static String env(String key, String defaultValue) {
        String value = System.getenv(key);
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        return value.trim();
    }
}
