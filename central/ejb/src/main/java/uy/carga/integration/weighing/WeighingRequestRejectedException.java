package uy.carga.integration.weighing;

/**
 * El nodo rechazó la consulta (un 4xx: clave inválida o parámetros mal armados) o falta la
 * clave. Es un error de configuración o de programación del central: reintentar daría lo mismo.
 */
public class WeighingRequestRejectedException extends RuntimeException {

    public WeighingRequestRejectedException(String message) {
        super(message);
    }
}
