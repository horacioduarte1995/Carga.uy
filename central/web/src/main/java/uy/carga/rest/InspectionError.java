package uy.carga.rest;

import uy.carga.domain.InspectionErrorCode;

/**
 * Cuerpo de error de fiscalización: {@code codigo} y mensaje.
 */
public class InspectionError {

    private String code;
    private String message;

    public InspectionError() {
    }

    public InspectionError(InspectionErrorCode code, String message) {
        this.code = code.name();
        this.message = message;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}
