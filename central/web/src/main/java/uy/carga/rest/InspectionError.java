package uy.carga.rest;

import uy.carga.domain.InspectionErrorCode;

/**
 * Cuerpo de error de fiscalización: {@code codigo} y mensaje.
 */
public class InspectionError {

    private String codigo;
    private String mensaje;

    public InspectionError() {
    }

    public InspectionError(InspectionErrorCode code, String message) {
        this.codigo = code.name();
        this.mensaje = message;
    }

    public String getCodigo() {
        return codigo;
    }

    public void setCodigo(String codigo) {
        this.codigo = codigo;
    }

    public String getMensaje() {
        return mensaje;
    }

    public void setMensaje(String mensaje) {
        this.mensaje = mensaje;
    }
}
