package uy.carga.pdi;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Padrón que el contenedor deja en {@code PDI_PERSONAS} al arrancar. No es una base:
 * es el archivo que copia {@code entrypoint.sh}. Cualquier otra cédula no existe.
 */
final class Personas {

    private static Map<String, Persona> porCedula;

    private Personas() {
    }

    static Persona buscar(String documento) {
        String cedula = digitos(documento);
        Persona persona = catalogo().get(cedula);
        return persona == null ? Persona.inexistente(cedula) : persona;
    }

    static String digitos(String documento) {
        if (documento == null) {
            return "";
        }
        StringBuilder digitos = new StringBuilder();
        for (int i = 0; i < documento.length(); i++) {
            char caracter = documento.charAt(i);
            if (caracter >= '0' && caracter <= '9') {
                digitos.append(caracter);
            }
        }
        return digitos.toString();
    }

    private static synchronized Map<String, Persona> catalogo() {
        if (porCedula == null) {
            porCedula = leer(texto(ruta()));
        }
        return porCedula;
    }

    static Path ruta() {
        String env = System.getenv("PDI_PERSONAS");
        if (env != null && !env.isBlank()) {
            return Path.of(env);
        }
        String prop = System.getProperty("pdi.personas");
        if (prop != null && !prop.isBlank()) {
            return Path.of(prop);
        }
        return Path.of("/data/personas.json");
    }

    private static String texto(Path path) {
        try {
            return Files.readString(path);
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo leer el padrón " + path, e);
        }
    }

    /** El archivo es una lista de objetos planos. Los valores no llevan comillas ni llaves. */
    static Map<String, Persona> leer(String json) {
        Map<String, Persona> personas = new LinkedHashMap<>();
        int cursor = 0;
        while (cursor < json.length()) {
            int open = json.indexOf('{', cursor);
            if (open < 0) {
                break;
            }
            int close = json.indexOf('}', open);
            if (close < 0) {
                break;
            }
            String object = json.substring(open + 1, close);
            Persona persona = new Persona();
            persona.nroDocumento = campo(object, "nroDocumento");
            persona.nombre1 = campo(object, "nombre1");
            persona.nombre2 = campo(object, "nombre2");
            persona.apellido1 = campo(object, "apellido1");
            persona.apellido2 = campo(object, "apellido2");
            persona.fechaNacimiento = campo(object, "fechaNacimiento");
            persona.sexo = campo(object, "sexo");
            persona.nacionalidad = campo(object, "nacionalidad");
            persona.lugarNacimiento = campo(object, "lugarNacimiento");
            persona.codError = 0;
            if (!persona.nroDocumento.isBlank()) {
                personas.put(digitos(persona.nroDocumento), persona);
            }
            cursor = close + 1;
        }
        return personas;
    }

    private static String campo(String object, String name) {
        String key = "\"" + name + "\"";
        int at = object.indexOf(key);
        if (at < 0) {
            return "";
        }
        int colon = object.indexOf(':', at + key.length());
        int start = object.indexOf('"', colon + 1);
        int end = object.indexOf('"', start + 1);
        if (start < 0 || end < 0) {
            return "";
        }
        return object.substring(start + 1, end);
    }
}
