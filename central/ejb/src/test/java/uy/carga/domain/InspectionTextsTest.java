package uy.carga.domain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class InspectionTextsTest {

    @Test
    void losLargosSonLosDeLaSpec() {
        assertEquals(1, InspectionTexts.DEFENSE_MIN);
        assertEquals(2000, InspectionTexts.DEFENSE_MAX);
        assertEquals(10, InspectionTexts.GROUNDS_MIN);
        assertEquals(2000, InspectionTexts.GROUNDS_MAX);
    }

    @Test
    void descargoRecortaYExigeEntreUnoYDosMil() throws InspectionException {
        assertEquals("a", InspectionTexts.defense("  a  "));
        assertEquals("hola mundo", InspectionTexts.defense("  hola mundo  "));
        assertEquals("x".repeat(2000), InspectionTexts.defense("x".repeat(2000)));
        assertInvalidData(() -> InspectionTexts.defense(null));
        assertInvalidData(() -> InspectionTexts.defense(""));
        assertInvalidData(() -> InspectionTexts.defense("   "));
        assertInvalidData(() -> InspectionTexts.defense("x".repeat(2001)));
    }

    @Test
    void fundamentoRecortaYExigeEntreDiezYDosMil() throws InspectionException {
        assertEquals("1234567890", InspectionTexts.grounds("  1234567890  "));
        assertEquals("y".repeat(2000), InspectionTexts.grounds("y".repeat(2000)));
        assertInvalidData(() -> InspectionTexts.grounds(null));
        assertInvalidData(() -> InspectionTexts.grounds(""));
        assertInvalidData(() -> InspectionTexts.grounds("   "));
        assertInvalidData(() -> InspectionTexts.grounds("123456789"));
        assertInvalidData(() -> InspectionTexts.grounds("y".repeat(2001)));
    }

    private static void assertInvalidData(Action action) {
        InspectionException ex = assertThrows(InspectionException.class, action::execute);
        assertEquals(InspectionErrorCode.DATO_INVALIDO, ex.getCode());
    }

    @FunctionalInterface
    private interface Action {
        void execute() throws InspectionException;
    }
}
