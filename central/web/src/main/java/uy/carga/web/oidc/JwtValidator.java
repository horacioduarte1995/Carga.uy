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

    private static final long TOLERANCIA_SEGUNDOS = 60;

    private JwtValidator() {
    }

    public static JsonObject validar(String jwt, String issuer, String audience, String clientSecret, JsonObject jwks)
            throws GubuyException {
        String[] partes = jwt.split("\\.");
        if (partes.length != 3) {
            throw new GubuyException("El id_token no tiene el formato esperado.");
        }
        JsonObject header = leerJson(partes[0]);
        String alg = texto(header, "alg");
        if (alg == null || "none".equalsIgnoreCase(alg)) {
            throw new GubuyException("El id_token no trae un algoritmo de firma aceptado.");
        }
        byte[] firma = base64Url(partes[2]);
        byte[] firmado = (partes[0] + "." + partes[1]).getBytes(StandardCharsets.US_ASCII);
        if ("RS256".equals(alg)) {
            verificarRsa(firmado, firma, texto(header, "kid"), jwks);
        } else if ("HS256".equals(alg)) {
            verificarHmac(firmado, firma, clientSecret);
        } else {
            throw new GubuyException("Algoritmo de firma no soportado: " + alg);
        }

        JsonObject payload = leerJson(partes[1]);
        if (!issuer.equals(texto(payload, "iss"))) {
            throw new GubuyException("El emisor del id_token no es gub.uy.");
        }
        if (!audienciaValida(payload.get("aud"), audience)) {
            throw new GubuyException("El id_token no es para este cliente.");
        }
        if (!payload.containsKey("exp") || payload.isNull("exp")) {
            throw new GubuyException("El id_token no trae vencimiento.");
        }
        JsonNumber exp = payload.getJsonNumber("exp");
        long ahora = Instant.now().getEpochSecond();
        if (exp.longValue() < ahora - TOLERANCIA_SEGUNDOS) {
            throw new GubuyException("El id_token esta vencido.");
        }
        return payload;
    }

    private static void verificarRsa(byte[] firmado, byte[] firma, String kid, JsonObject jwks) throws GubuyException {
        JsonObject jwk = buscarClave(jwks, kid);
        try {
            BigInteger modulo = new BigInteger(1, base64Url(texto(jwk, "n")));
            BigInteger exponente = new BigInteger(1, base64Url(texto(jwk, "e")));
            PublicKey clave = KeyFactory.getInstance("RSA").generatePublic(new RSAPublicKeySpec(modulo, exponente));
            Signature signature = Signature.getInstance("SHA256withRSA");
            signature.initVerify(clave);
            signature.update(firmado);
            if (!signature.verify(firma)) {
                throw new GubuyException("La firma del id_token no es valida.");
            }
        } catch (GeneralSecurityException ex) {
            throw new GubuyException("No se pudo verificar la firma del id_token.");
        }
    }

    private static void verificarHmac(byte[] firmado, byte[] firma, String clientSecret) throws GubuyException {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(clientSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] esperada = mac.doFinal(firmado);
            if (!java.security.MessageDigest.isEqual(esperada, firma)) {
                throw new GubuyException("La firma del id_token no es valida.");
            }
        } catch (GeneralSecurityException ex) {
            throw new GubuyException("No se pudo verificar la firma del id_token.");
        }
    }

    private static JsonObject buscarClave(JsonObject jwks, String kid) throws GubuyException {
        if (jwks == null) {
            throw new GubuyException("gub.uy no publico sus claves de firma.");
        }
        JsonArray keys = jwks.getJsonArray("keys");
        if (keys == null || keys.isEmpty()) {
            throw new GubuyException("gub.uy no publico sus claves de firma.");
        }
        JsonObject unica = null;
        for (JsonValue valor : keys) {
            if (valor.getValueType() != JsonValue.ValueType.OBJECT) {
                continue;
            }
            JsonObject clave = valor.asJsonObject();
            if (!"RSA".equals(texto(clave, "kty"))) {
                continue;
            }
            if (kid != null && kid.equals(texto(clave, "kid"))) {
                return clave;
            }
            if (unica == null) {
                unica = clave;
            }
        }
        if (kid == null && unica != null) {
            return unica;
        }
        throw new GubuyException("No esta la clave que firmo el id_token.");
    }

    private static boolean audienciaValida(JsonValue aud, String clientId) {
        if (aud == null) {
            return false;
        }
        if (aud.getValueType() == JsonValue.ValueType.STRING) {
            return clientId.equals(((JsonString) aud).getString());
        }
        if (aud.getValueType() == JsonValue.ValueType.ARRAY) {
            for (JsonValue valor : aud.asJsonArray()) {
                if (valor.getValueType() == JsonValue.ValueType.STRING
                        && clientId.equals(((JsonString) valor).getString())) {
                    return true;
                }
            }
        }
        return false;
    }

    private static JsonObject leerJson(String parte) throws GubuyException {
        try (JsonReader reader = Json.createReader(new StringReader(new String(base64Url(parte), StandardCharsets.UTF_8)))) {
            return reader.readObject();
        } catch (RuntimeException ex) {
            throw new GubuyException("No se pudo leer el id_token.");
        }
    }

    private static String texto(JsonObject json, String clave) {
        if (json == null || !json.containsKey(clave) || json.isNull(clave)) {
            return null;
        }
        JsonValue valor = json.get(clave);
        if (valor.getValueType() != JsonValue.ValueType.STRING) {
            return null;
        }
        return ((JsonString) valor).getString();
    }

    static byte[] base64Url(String valor) {
        return Base64.getUrlDecoder().decode(pad(valor));
    }

    private static String pad(String valor) {
        int resto = valor.length() % 4;
        if (resto == 0) {
            return valor;
        }
        return valor + "====".substring(resto);
    }
}
