package uy.carga.persistence;

import org.junit.jupiter.api.Test;
import uy.carga.domain.Locality;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LocalityCatalogTest {

    private final List<Locality> localities = LocalityCatalogStartup.read();

    @Test
    void hasEveryDepartmentalCapital() {
        // Las 19 capitales, más ciudades con frontera, puerto o cruce de rutas
        assertEquals(19, localities.stream().map(Locality::getDepartment).distinct().count());
        assertEquals(30, localities.size());
    }

    @Test
    void namesAreUnique() {
        assertEquals(localities.size(), localities.stream().map(Locality::getName).distinct().count());
    }

    // Un signo cambiado o latitud y longitud al revés dejarían una ciudad fuera del país
    @Test
    void everyLocalityIsInsideUruguay() {
        for (Locality locality : localities) {
            assertTrue(locality.getLatitude() > -35.1 && locality.getLatitude() < -30.0, locality.getName());
            assertTrue(locality.getLongitude() > -58.5 && locality.getLongitude() < -53.0, locality.getName());
        }
    }

    // Los que usa la Guía de Postman
    @Test
    void hasTheDemoTrip() {
        List<String> names = localities.stream().map(Locality::getName).toList();
        assertTrue(names.containsAll(List.of("Montevideo", "Paysandú")));
    }
}
