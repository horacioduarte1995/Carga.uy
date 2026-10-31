package uy.carga.integration.pdi;

/** La PDI no contestó o contestó algo que no es el servicio. Se reintenta y puede abrir el circuito. */
public class PdiUnavailableException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public PdiUnavailableException(String message) {
        super(message);
    }

    public PdiUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
