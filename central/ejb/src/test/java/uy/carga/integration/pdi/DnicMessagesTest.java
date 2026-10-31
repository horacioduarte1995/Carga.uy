package uy.carga.integration.pdi;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DnicMessagesTest {

    @Test
    void theRequestNamesTheDnicOperationAndTheCedula() {
        String body = DnicMessages.request("11111111", "http://pdi:8080/dnic");

        assertTrue(body.contains("wsa:Action>http://ws.dnic.gub.uy/obtPersonaPorDoc"));
        assertTrue(body.contains("<nroDocumento>11111111</nroDocumento>"));
        assertTrue(body.contains("<wsa:To>http://pdi:8080/dnic</wsa:To>"));
    }

    @Test
    void anAdultAnswerKeepsTheBirthDate() {
        PdiLookup.Found found = assertInstanceOf(PdiLookup.Found.class, DnicMessages.parse(persona("0", "1985-03-15")));

        assertEquals(LocalDate.of(1985, 3, 15), found.birthDate());
        assertEquals("Ana María", found.givenNames());
        assertEquals("López García", found.surnames());
        assertTrue(found.ofAge(LocalDate.of(2026, 10, 31)));
    }

    @Test
    void aMinorIsNotOfAge() {
        PdiLookup.Found found = assertInstanceOf(PdiLookup.Found.class, DnicMessages.parse(persona("0", "2015-06-01")));

        assertFalse(found.ofAge(LocalDate.of(2026, 10, 31)));
    }

    @Test
    void aMissingPersonIsNotATransportFailure() {
        assertInstanceOf(PdiLookup.NotFound.class, DnicMessages.parse(persona("1", "")));
    }

    private static String persona(String code, String birth) {
        return """
                <soap:Envelope xmlns:soap="http://schemas.xmlsoap.org/soap/envelope/">
                  <soap:Body>
                    <obtPersonaPorDocResponse xmlns="http://ws.dnic.gub.uy/">
                      <persona>
                        <nroDocumento>11111111</nroDocumento>
                        <nombre1>Ana</nombre1><nombre2>María</nombre2>
                        <apellido1>López</apellido1><apellido2>García</apellido2>
                        <fechaNacimiento>%s</fechaNacimiento>
                        <sexo>F</sexo><nacionalidad>URY</nacionalidad>
                        <lugarNacimiento>Montevideo</lugarNacimiento>
                        <codError>%s</codError>
                      </persona>
                    </obtPersonaPorDocResponse>
                  </soap:Body>
                </soap:Envelope>
                """.formatted(birth, code);
    }
}
