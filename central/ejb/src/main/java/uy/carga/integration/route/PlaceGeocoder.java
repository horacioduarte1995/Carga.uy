package uy.carga.integration.route;

import jakarta.ejb.Singleton;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import uy.carga.domain.GeocodedPlace;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Texto de una localidad a coordenadas, con Nominatim (RNF-03). El servidor público pide como
 * máximo una consulta por segundo y un User-Agent identificable. Lo ya resuelto queda en
 * {@code geocode_cache}.
 */
@Singleton
public class PlaceGeocoder {

    static final String URL_ENV = "NOMINATIM_URL";
    static final String AGENT_ENV = "NOMINATIM_USER_AGENT";
    static final String DEFAULT_URL = "https://nominatim.openstreetmap.org";
    static final String DEFAULT_AGENT = "Carga.UY/1.0 (laboratorio JAVA EE, Uruguay)";

    private static final Logger LOG = Logger.getLogger(PlaceGeocoder.class.getName());
    private static final Pattern LAT_LON = Pattern.compile(
            "\"lat\"\\s*:\\s*\"(-?\\d+(?:\\.\\d+)?)\"\\s*,\\s*\"lon\"\\s*:\\s*\"(-?\\d+(?:\\.\\d+)?)\"");
    private static final Pattern DISPLAY_NAME = Pattern.compile(
            "\"display_name\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"");

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();

    @PersistenceContext(unitName = "centralPersistenceUnit")
    private EntityManager em;

    private long nextRequestAt;

    public Outcome locate(String address, String name, String department) {
        String query = queryOf(address, name, department);
        GeocodedPlace cached = em.find(GeocodedPlace.class, query);
        if (cached != null) {
            return Outcome.found(cached.getLatitude(), cached.getLongitude());
        }
        try {
            String body = nominatim("/search?format=jsonv2&limit=1&countrycodes=uy&q="
                    + URLEncoder.encode(query, StandardCharsets.UTF_8));
            if (body == null) {
                return Outcome.unavailable();
            }
            Optional<double[]> point = parse(body);
            if (point.isEmpty()) {
                return Outcome.notFound();
            }
            GeocodedPlace place = new GeocodedPlace();
            place.setQuery(query);
            place.setLatitude(point.get()[0]);
            place.setLongitude(point.get()[1]);
            em.persist(place);
            return Outcome.found(place.getLatitude(), place.getLongitude());
        } catch (IOException e) {
            LOG.log(Level.WARNING, "Nominatim no respondió", e);
            return Outcome.unavailable();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Outcome.unavailable();
        }
    }

    /** Hasta cinco direcciones reales. Lista vacía si Nominatim no tiene esa calle. */
    public Suggestions suggest(String address, String name, String department) {
        if (address == null || address.isBlank()) {
            return Suggestions.notFound();
        }
        String query = queryOf(address, name, department);
        try {
            String body = nominatim("/search?format=jsonv2&limit=5&countrycodes=uy&q="
                    + URLEncoder.encode(query, StandardCharsets.UTF_8));
            if (body == null) {
                return Suggestions.unavailable();
            }
            List<Suggestion> hits = parseSuggestions(body);
            return hits.isEmpty() ? Suggestions.notFound() : Suggestions.found(hits);
        } catch (IOException e) {
            LOG.log(Level.WARNING, "Nominatim no respondió", e);
            return Suggestions.unavailable();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Suggestions.unavailable();
        }
    }

    /** La dirección adelante, para que el punto caiga en la calle y no en el centro de la ciudad. */
    static String queryOf(String address, String name, String department) {
        String place = name + ", " + department + ", Uruguay";
        if (address == null || address.isBlank()) {
            return place;
        }
        return address.trim() + ", " + place;
    }

    /** El primer resultado de Nominatim, o vacío si la lista viene vacía. */
    static Optional<double[]> parse(String body) {
        if (body == null) {
            return Optional.empty();
        }
        Matcher matcher = LAT_LON.matcher(body);
        if (!matcher.find()) {
            return Optional.empty();
        }
        return Optional.of(new double[] {Double.parseDouble(matcher.group(1)), Double.parseDouble(matcher.group(2))});
    }

    /** Cada resultado trae lat, lon y, más adelante, display_name. Se emparejan en ese orden. */
    static List<Suggestion> parseSuggestions(String body) {
        if (body == null) {
            return List.of();
        }
        Matcher points = LAT_LON.matcher(body);
        Matcher names = DISPLAY_NAME.matcher(body);
        List<Suggestion> hits = new ArrayList<>();
        while (hits.size() < 5 && points.find() && names.find()) {
            hits.add(new Suggestion(
                    unescape(names.group(1)),
                    Double.parseDouble(points.group(1)),
                    Double.parseDouble(points.group(2))));
        }
        return hits;
    }

    static String unescape(String raw) {
        StringBuilder out = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char current = raw.charAt(i);
            if (current != '\\' || i + 1 >= raw.length()) {
                out.append(current);
                continue;
            }
            char next = raw.charAt(++i);
            switch (next) {
                case '"', '\\', '/' -> out.append(next);
                case 'n' -> out.append('\n');
                case 'u' -> {
                    if (i + 4 >= raw.length()) {
                        break;
                    }
                    out.append((char) Integer.parseInt(raw.substring(i + 1, i + 5), 16));
                    i += 4;
                }
                default -> out.append(next);
            }
        }
        return out.toString();
    }

    /** Cuerpo JSON, o null si Nominatim no respondió bien. */
    private String nominatim(String pathAndQuery) throws IOException, InterruptedException {
        pace();
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl() + pathAndQuery))
                .timeout(Duration.ofSeconds(8))
                .header("User-Agent", userAgent())
                .header("Accept", "application/json")
                .GET()
                .build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            LOG.warning("Nominatim respondió " + response.statusCode());
            return null;
        }
        return response.body();
    }

    private synchronized void pace() throws InterruptedException {
        long wait = nextRequestAt - System.currentTimeMillis();
        if (wait > 0) {
            Thread.sleep(wait);
        }
        nextRequestAt = System.currentTimeMillis() + 1000;
    }

    private static String baseUrl() {
        String value = System.getenv(URL_ENV);
        if (value == null || value.isBlank()) {
            return DEFAULT_URL;
        }
        String url = value.trim();
        while (url.endsWith("/")) {
            url = url.substring(0, url.length() - 1);
        }
        return url;
    }

    private static String userAgent() {
        String value = System.getenv(AGENT_ENV);
        if (value == null || value.isBlank()) {
            return DEFAULT_AGENT;
        }
        return value.trim();
    }

    public enum Status { FOUND, NOT_FOUND, UNAVAILABLE }

    public record Outcome(Status status, Double latitude, Double longitude) {

        public static Outcome found(double latitude, double longitude) {
            return new Outcome(Status.FOUND, latitude, longitude);
        }

        public static Outcome notFound() {
            return new Outcome(Status.NOT_FOUND, null, null);
        }

        public static Outcome unavailable() {
            return new Outcome(Status.UNAVAILABLE, null, null);
        }
    }

    public record Suggestion(String label, double latitude, double longitude) {}

    public record Suggestions(Status status, List<Suggestion> hits) {

        public static Suggestions found(List<Suggestion> hits) {
            return new Suggestions(Status.FOUND, List.copyOf(hits));
        }

        public static Suggestions notFound() {
            return new Suggestions(Status.NOT_FOUND, List.of());
        }

        public static Suggestions unavailable() {
            return new Suggestions(Status.UNAVAILABLE, List.of());
        }
    }
}
