package uy.carga.integration.weighing;

/**
 * El nodo de balanzas no respondió, tardó demasiado, contestó con un error 5xx o devolvió algo
 * que no se puede leer. Puede ser pasajero, así que se reintenta.
 */
public class WeighingNodeUnavailableException extends RuntimeException {

    public WeighingNodeUnavailableException(String message) {
        super(message);
    }

    public WeighingNodeUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
