package uy.carga.web.oidc;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Datos del cliente OIDC de pruebas. El secreto entra por variable de entorno
 * y no se guarda en el codigo.
 *
 * {@code GUBUY_REDIRECT_URI} es la vuelta registrada en gub.uy y queda en el central.
 * {@code GUBUY_FRONT_URL} es la página a la que el central manda el navegador después.
 */
public final class GubuyConfig {

    private static final String FRONT = "http://localhost:5173";

    private static final String ISSUER = "https://auth-testing.iduruguay.gub.uy/oidc/v1";

    private GubuyConfig() {
    }

    public static String issuer() {
        return env("GUBUY_ISSUER", ISSUER);
    }

    public static String clientId() {
        return env("GUBUY_CLIENT_ID", "890192");
    }

    public static String clientSecret() {
        return env("GUBUY_CLIENT_SECRET", "");
    }

    public static boolean secretConfigured() {
        return !clientSecret().isBlank();
    }

    public static String redirectUri() {
        return env("GUBUY_REDIRECT_URI", "http://localhost:8080");
    }

    public static String logoutRedirectUri() {
        return redirectUri() + "/logout";
    }

    /** Origen del front, sin barra final. */
    public static String frontUrl() {
        return stripTrailingSlash(env("GUBUY_FRONT_URL", FRONT));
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

    public static String authorizeEndpoint() {
        return issuer() + "/authorize";
    }

    public static String tokenEndpoint() {
        return issuer() + "/token";
    }

    public static String userinfoEndpoint() {
        return issuer() + "/userinfo";
    }

    public static String jwksEndpoint() {
        return issuer() + "/jwks";
    }

    public static String logoutEndpoint() {
        return issuer() + "/logout";
    }

    public static String scope() {
        return "openid personal_info email document";
    }

    private static String env(String key, String defaultValue) {
        String value = System.getenv(key);
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        return value.trim();
    }
}
