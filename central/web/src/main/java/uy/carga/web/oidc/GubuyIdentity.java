package uy.carga.web.oidc;

import jakarta.json.JsonObject;
import jakarta.json.JsonString;
import jakarta.json.JsonValue;

/**
 * Datos minimos que carga.uy toma de gub.uy: uid, nombre, correo y cedula.
 */
public final class GubuyIdentity {

    private final String uid;
    private final String name;
    private final String email;
    private final String nationalId;

    private GubuyIdentity(String uid, String name, String email, String nationalId) {
        this.uid = uid;
        this.name = name;
        this.email = email;
        this.nationalId = nationalId;
    }

    public static GubuyIdentity from(JsonObject userinfo, JsonObject idToken) throws GubuyException {
        String uid = firstOf(userinfo, idToken, "uid", "sub");
        if (uid == null) {
            throw new GubuyException("Keycloak no devolvio el identificador del ciudadano.");
        }
        String name = firstOf(userinfo, idToken, "nombre_completo", "name");
        if (name == null) {
            String firstName = firstOf(userinfo, idToken, "primer_nombre", "given_name");
            String lastName = firstOf(userinfo, idToken, "primer_apellido", "family_name");
            if (firstName != null && lastName != null) {
                name = firstName + " " + lastName;
            } else if (firstName != null) {
                name = firstName;
            }
        }
        return new GubuyIdentity(
                uid,
                name,
                firstOf(userinfo, idToken, "email"),
                firstOf(userinfo, idToken, "numero_documento"));
    }

    private static String firstOf(JsonObject primary, JsonObject secondary, String... keys) {
        String value = read(primary, keys);
        return value != null ? value : read(secondary, keys);
    }

    private static String read(JsonObject json, String... keys) {
        if (json == null) {
            return null;
        }
        for (String key : keys) {
            JsonValue value = json.get(key);
            if (value == null || value.getValueType() == JsonValue.ValueType.NULL) {
                continue;
            }
            if (value.getValueType() == JsonValue.ValueType.STRING) {
                String text = ((JsonString) value).getString().trim();
                if (!text.isEmpty()) {
                    return text;
                }
            }
        }
        return null;
    }

    public String getUid() {
        return uid;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public String getNationalId() {
        return nationalId;
    }
}
