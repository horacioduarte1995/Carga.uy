package uy.carga.web.oidc;

import jakarta.json.Json;
import jakarta.json.JsonArray;
import jakarta.json.JsonNumber;
import jakarta.json.JsonObject;
import jakarta.json.JsonReader;
import jakarta.json.JsonString;
import jakarta.json.JsonValue;
import java.io.StringReader;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.RSAPublicKeySpec;
import java.time.Instant;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Valida firma, emisor, audiencia y vigencia de un id_token.
 * Acepta RS256 (clave publica del JWKS) o HS256 (client secret).
 */
public final class JwtValidator {

    private static final long TOLERANCE_SECONDS = 60;

    private JwtValidator() {
    }

    public static JsonObject validate(String jwt, String issuer, String audience, String clientSecret, JsonObject jwks)
            throws GubuyException {
        String[] parts = jwt.split("\\.");
        if (parts.length != 3) {
            throw new GubuyException("El id_token no tiene el formato esperado.");
        }
        JsonObject header = readJson(parts[0]);
        String alg = text(header, "alg");
        if (alg == null || "none".equalsIgnoreCase(alg)) {
            throw new GubuyException("El id_token no trae un algoritmo de firma aceptado.");
        }
        byte[] signatureBytes = base64Url(parts[2]);
        byte[] signedBytes = (parts[0] + "." + parts[1]).getBytes(StandardCharsets.US_ASCII);
        if ("RS256".equals(alg)) {
            verifyRsa(signedBytes, signatureBytes, text(header, "kid"), jwks);
        } else if ("HS256".equals(alg)) {
            verifyHmac(signedBytes, signatureBytes, clientSecret);
        } else {
            throw new GubuyException("Algoritmo de firma no soportado: " + alg);
        }

        JsonObject payload = readJson(parts[1]);
        if (!issuerAccepted(issuer, text(payload, "iss"))) {
            throw new GubuyException("El emisor del id_token no es Keycloak.");
            // gub.uy: throw new GubuyException("El emisor del id_token no es gub.uy.");
        }
        if (!isValidAudience(payload.get("aud"), audience)) {
            throw new GubuyException("El id_token no es para este cliente.");
        }
        if (!payload.containsKey("exp") || payload.isNull("exp")) {
            throw new GubuyException("El id_token no trae vencimiento.");
        }
        JsonNumber exp = payload.getJsonNumber("exp");
        long now = Instant.now().getEpochSecond();
        if (exp.longValue() < now - TOLERANCE_SECONDS) {
            throw new GubuyException("El id_token esta vencido.");
        }
        return payload;
    }

    private static void verifyRsa(byte[] signedBytes, byte[] signatureBytes, String kid, JsonObject jwks) throws GubuyException {
        JsonObject jwk = findKey(jwks, kid);
        try {
            BigInteger modulus = new BigInteger(1, base64Url(text(jwk, "n")));
            BigInteger exponent = new BigInteger(1, base64Url(text(jwk, "e")));
            PublicKey key = KeyFactory.getInstance("RSA").generatePublic(new RSAPublicKeySpec(modulus, exponent));
            Signature signature = Signature.getInstance("SHA256withRSA");
            signature.initVerify(key);
            signature.update(signedBytes);
            if (!signature.verify(signatureBytes)) {
                throw new GubuyException("La firma del id_token no es valida.");
            }
        } catch (GeneralSecurityException ex) {
            throw new GubuyException("No se pudo verificar la firma del id_token.");
        }
    }

    private static void verifyHmac(byte[] signedBytes, byte[] signatureBytes, String clientSecret) throws GubuyException {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(clientSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] expected = mac.doFinal(signedBytes);
            if (!java.security.MessageDigest.isEqual(expected, signatureBytes)) {
                throw new GubuyException("La firma del id_token no es valida.");
            }
        } catch (GeneralSecurityException ex) {
            throw new GubuyException("No se pudo verificar la firma del id_token.");
        }
    }

    private static JsonObject findKey(JsonObject jwks, String kid) throws GubuyException {
        if (jwks == null) {
            throw new GubuyException("Keycloak no publico sus claves de firma.");
        }
        JsonArray keys = jwks.getJsonArray("keys");
        if (keys == null || keys.isEmpty()) {
            throw new GubuyException("Keycloak no publico sus claves de firma.");
        }
        JsonObject single = null;
        for (JsonValue value : keys) {
            if (value.getValueType() != JsonValue.ValueType.OBJECT) {
                continue;
            }
            JsonObject key = value.asJsonObject();
            if (!"RSA".equals(text(key, "kty"))) {
                continue;
            }
            if (kid != null && kid.equals(text(key, "kid"))) {
                return key;
            }
            if (single == null) {
                single = key;
            }
        }
        if (kid == null && single != null) {
            return single;
        }
        throw new GubuyException("No esta la clave que firmo el id_token.");
    }

    /**
     * Acepta el issuer configurado y también el mismo realm anunciado con otro host
     * ({@code localhost}, {@code keycloak}, {@code 10.0.2.2}): Keycloak pone en {@code iss}
     * el host por el que se pidió el token.
     */
    static boolean issuerAccepted(String expected, String actual) {
        if (expected != null && expected.equals(actual)) {
            return true;
        }
        String realm = "/realms/carga";
        return expected != null && actual != null && expected.endsWith(realm) && actual.endsWith(realm);
    }

    private static boolean isValidAudience(JsonValue aud, String clientId) {
        if (aud == null) {
            return false;
        }
        if (aud.getValueType() == JsonValue.ValueType.STRING) {
            return clientId.equals(((JsonString) aud).getString());
        }
        if (aud.getValueType() == JsonValue.ValueType.ARRAY) {
            for (JsonValue value : aud.asJsonArray()) {
                if (value.getValueType() == JsonValue.ValueType.STRING
                        && clientId.equals(((JsonString) value).getString())) {
                    return true;
                }
            }
        }
        return false;
    }

    private static JsonObject readJson(String part) throws GubuyException {
        try (JsonReader reader = Json.createReader(new StringReader(new String(base64Url(part), StandardCharsets.UTF_8)))) {
            return reader.readObject();
        } catch (RuntimeException ex) {
            throw new GubuyException("No se pudo leer el id_token.");
        }
    }

    private static String text(JsonObject json, String key) {
        if (json == null || !json.containsKey(key) || json.isNull(key)) {
            return null;
        }
        JsonValue value = json.get(key);
        if (value.getValueType() != JsonValue.ValueType.STRING) {
            return null;
        }
        return ((JsonString) value).getString();
    }

    static byte[] base64Url(String value) {
        return Base64.getUrlDecoder().decode(pad(value));
    }

    private static String pad(String value) {
        int remainder = value.length() % 4;
        if (remainder == 0) {
            return value;
        }
        return value + "====".substring(remainder);
    }
}
