package uy.carga.business.exception;

/**
 * El usuario no tiene el rol que pide la operación (letra, Seguridad 3: la autorización se
 * controla en la capa de servicios). Es checked para que el contenedor EJB la pase tal cual: una
 * de runtime la loguearía como error y le llegaría al cliente envuelta en una EJBException
 * (Jakarta Enterprise Beans 4.0, §9.2.1 y §9.3.1).
 */
public class AccessDeniedException extends Exception {

    private static final long serialVersionUID = 1L;

    public AccessDeniedException(String message) {
        super(message);
    }
}
