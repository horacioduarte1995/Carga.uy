package uy.carga.rest;

import uy.carga.domain.CodigoFiscalizacion;

/**
 * Cuerpo de error de fiscalización: {@code codigo} y mensaje.
 */
public class ErrorFiscalizacion {

    private String codigo;
    private String mensaje;

    public ErrorFiscalizacion() {
    }

    public ErrorFiscalizacion(CodigoFiscalizacion codigo, String mensaje) {
        this.codigo = codigo.name();
        this.mensaje = mensaje;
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
