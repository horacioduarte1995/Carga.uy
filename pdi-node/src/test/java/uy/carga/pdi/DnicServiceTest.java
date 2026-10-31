package uy.carga.pdi;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DnicServiceTest {

    static {
        Path file = Path.of("personas.json");
        if (!Files.exists(file)) {
            file = Path.of("pdi-node", "personas.json");
        }
        System.setProperty("pdi.personas", file.toAbsolutePath().toString());
    }

    private final DnicService service = new DnicService();

    @Test
    void anAdultCedulaReturnsTheBirthDate() {
        Persona persona = service.obtPersonaPorDoc("1.111.111-1");

        assertEquals(0, persona.codError);
        assertEquals("1985-03-15", persona.fechaNacimiento);
        assertEquals("Ana", persona.nombre1);
        assertEquals("López", persona.apellido1);
    }

    @Test
    void aMinorCedulaIsStillReturned() {
        Persona persona = service.obtPersonaPorDoc("22222222");

        assertEquals(0, persona.codError);
        assertEquals("2015-06-01", persona.fechaNacimiento);
    }

    @Test
    void anUnknownCedulaIsReportedAsMissing() {
        Persona persona = service.obtPersonaPorDoc("33333333");

        assertEquals(1, persona.codError);
    }

    @Test
    void theVersionOperationNamesTheService() {
        assertEquals(DnicService.VERSION, service.producto());
    }
}
