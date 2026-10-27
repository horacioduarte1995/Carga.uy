package uy.carga.web.oidc;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class GubuyConfigTest {

    @Test
    void citizenLandsOnVehicles() {
        assertEquals(
                "http://localhost:5173/#/vehiculos",
                GubuyConfig.frontReturn("http://localhost:5173/", "/waybills"));
    }

    @Test
    void officialLandsOnTheRoute() {
        assertEquals(
                "http://localhost:5173/#/ruta",
                GubuyConfig.frontReturn("http://localhost:5173", "/official"));
    }

    @Test
    void driverAndCompanyLinkLandOnTheFront() {
        assertEquals("http://localhost:5173/", GubuyConfig.frontReturn("http://localhost:5173", "/driver"));
        assertEquals("http://localhost:5173/", GubuyConfig.frontReturn("http://localhost:5173/", "/profile/company"));
    }

    @Test
    void aRejectedLoginReturnsToTheFrontWithTheMessage() {
        assertEquals(
                "http://localhost:5173/?error=El+state+no+coincide.",
                GubuyConfig.frontError("http://localhost:5173/", "El state no coincide."));
    }
}
