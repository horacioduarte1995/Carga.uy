package uy.carga.web.oidc;

import jakarta.json.JsonObject;
import jakarta.json.JsonString;
import jakarta.json.JsonValue;

/**
 * Datos minimos que carga.uy toma de gub.uy: uid, nombre, correo y cedula.
 */
public final class IdentidadGubuy {

    private final String uid;
    private final String nombre;
    private final String email;
    private final String cedula;

    private IdentidadGubuy(String uid, String nombre, String email, String cedula) {
        this.uid = uid;
        this.nombre = nombre;
        this.email = email;
        this.cedula = cedula;
    }

    public static IdentidadGubuy desde(JsonObject userinfo, JsonObject idToken) throws GubuyException {
        String uid = primero(userinfo, idToken, "uid", "sub");
        if (uid == null) {
            throw new GubuyException("gub.uy no devolvio el identificador del ciudadano.");
        }
        String nombre = primero(userinfo, idToken, "nombre_completo", "name");
        if (nombre == null) {
            String primero = primero(userinfo, idToken, "primer_nombre", "given_name");
            String apellido = primero(userinfo, idToken, "primer_apellido", "family_name");
            if (primero != null && apellido != null) {
                nombre = primero + " " + apellido;
            } else if (primero != null) {
                nombre = primero;
            }
        }
        return new IdentidadGubuy(
                uid,
                nombre,
                primero(userinfo, idToken, "email"),
                primero(userinfo, idToken, "numero_documento"));
    }

    private static String primero(JsonObject primero, JsonObject segundo, String... claves) {
        String valor = leer(primero, claves);
        return valor != null ? valor : leer(segundo, claves);
    }

    private static String leer(JsonObject json, String... claves) {
        if (json == null) {
            return null;
        }
        for (String clave : claves) {
            JsonValue valor = json.get(clave);
            if (valor == null || valor.getValueType() == JsonValue.ValueType.NULL) {
                continue;
            }
            if (valor.getValueType() == JsonValue.ValueType.STRING) {
                String texto = ((JsonString) valor).getString().trim();
                if (!texto.isEmpty()) {
                    return texto;
                }
            }
        }
        return null;
    }

    public String getUid() {
        return uid;
    }

    public String getNombre() {
        return nombre;
    }

    public String getEmail() {
        return email;
    }

    public String getCedula() {
        return cedula;
    }
}
