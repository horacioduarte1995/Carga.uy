package uy.carga.pdi;

import jakarta.jws.WebMethod;
import jakarta.jws.WebParam;
import jakarta.jws.WebResult;
import jakarta.jws.WebService;
import jakarta.jws.soap.SOAPBinding;
import jakarta.xml.ws.soap.Addressing;

import java.time.Duration;
import java.util.logging.Logger;

/**
 * Simulador del Servicio Básico de Información de la DNIC, publicado en la PDI.
 * La AGESIC lo describe así: consultar los datos filiatorios de una cédula, y conocer la versión
 * del web service. El WSDL real no es público; las operaciones y los campos siguen esa descripción
 * y el convenio DNIC-AGESIC (nombres, apellidos, fecha y lugar de nacimiento, sexo, nacionalidad).
 *
 * SOAP 1.1 y WS-Addressing, que es lo que la PGE pide para invocar un servicio del proxy.
 * {@code SIMULATE_UNAVAILABLE=true} deja colgada la consulta, para la prueba de performance.
 * {@code SIMULATE_DELAY} (por ejemplo PT3S) demora la respuesta.
 */
@WebService(targetNamespace = "http://ws.dnic.gub.uy/", name = "Dnic", serviceName = "DnicService",
        portName = "DnicPort")
@SOAPBinding(style = SOAPBinding.Style.DOCUMENT, use = SOAPBinding.Use.LITERAL,
        parameterStyle = SOAPBinding.ParameterStyle.WRAPPED)
@Addressing(enabled = true, required = false)
public class DnicService {

    static final String ACTION_PERSONA = "http://ws.dnic.gub.uy/obtPersonaPorDoc";
    static final String VERSION = "DNIC-ServicioBasico-1.0";

    private static final Logger LOG = Logger.getLogger(DnicService.class.getName());
    private static final Duration UNAVAILABLE = Duration.ofSeconds(30);

    @WebMethod(action = ACTION_PERSONA)
    @WebResult(name = "persona")
    public Persona obtPersonaPorDoc(@WebParam(name = "nroDocumento") String nroDocumento) {
        esperar();
        Persona persona = Personas.buscar(nroDocumento);
        LOG.info("obtPersonaPorDoc documento=" + Personas.digitos(nroDocumento) + " codError=" + persona.codError);
        return persona;
    }

    /** La publicación de AGESIC dice que el servicio también informa la versión del web service. */
    @WebMethod(action = "http://ws.dnic.gub.uy/producto")
    @WebResult(name = "version")
    public String producto() {
        return VERSION;
    }

    private static void esperar() {
        String unavailable = System.getenv("SIMULATE_UNAVAILABLE");
        Duration delay = "true".equalsIgnoreCase(unavailable) ? UNAVAILABLE : delayOf(System.getenv("SIMULATE_DELAY"));
        if (delay.isZero() || delay.isNegative()) {
            return;
        }
        try {
            Thread.sleep(delay.toMillis());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static Duration delayOf(String value) {
        if (value == null || value.isBlank() || "PT0S".equals(value.trim())) {
            return Duration.ZERO;
        }
        try {
            return Duration.parse(value.trim());
        } catch (RuntimeException e) {
            LOG.warning("SIMULATE_DELAY inválido: " + value);
            return Duration.ZERO;
        }
    }
}
