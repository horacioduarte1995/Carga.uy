package uy.carga.web.oidc;

/**
 * Datos del cliente OIDC de pruebas. El secreto entra por variable de entorno
 * y no se guarda en el codigo.
 */
public final class GubuyConfig {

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
