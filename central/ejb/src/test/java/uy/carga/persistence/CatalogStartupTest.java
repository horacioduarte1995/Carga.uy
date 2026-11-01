package uy.carga.persistence;

import org.junit.jupiter.api.Test;
import uy.carga.business.detection.DetectionKey;
import uy.carga.business.detection.ExcessWeightRule;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CatalogStartupTest {

    private final CatalogStartup.CatalogDocument catalog = CatalogStartup.read();

    @Test
    void loadsThePreloadedNames() {
        assertEquals(List.of(
                "Agropecuario",
                "Forestal",
                "Industrial",
                "Comercial",
                "Minería y construcción",
                "Combustibles y químicos"), catalog.getIndustries());
        assertEquals(9, catalog.getCargoTypes().size());
        assertTrue(catalog.getCargoTypes().containsAll(List.of(
                "Granos", "Arroz a granel", "Madera", "Celulosa", "Ganado en pie",
                "Contenedor", "Combustible", "Materiales de construcción", "Carga general")));
    }

    @Test
    void namesAreUnique() {
        assertEquals(catalog.getIndustries().size(), catalog.getIndustries().stream().distinct().count());
        assertEquals(catalog.getCargoTypes().size(), catalog.getCargoTypes().stream().distinct().count());
    }

    @Test
    void theFlagIsOnlyTheWordTrue() {
        assertTrue(TestDataStartup.enabled("true"));
        assertTrue(TestDataStartup.enabled(" TRUE "));
        assertFalse(TestDataStartup.enabled(null));
        assertFalse(TestDataStartup.enabled("false"));
        assertFalse(TestDataStartup.enabled(""));
    }

    @Test
    void excessCasesUseTheEngineKey() {
        String weighingId = TestDataSeedBean.weighingId(1);
        assertEquals("f15e0001-0000-4000-8000-000000000001", weighingId);
        assertEquals(DetectionKey.perFact(ExcessWeightRule.RULE, weighingId).value(),
                TestDataSeedBean.excessDetectionKey(weighingId));
    }
}
