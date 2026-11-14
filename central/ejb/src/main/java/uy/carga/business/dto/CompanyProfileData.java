package uy.carga.business.dto;

import java.io.Serializable;
import lombok.Getter;
import lombok.Setter;

/**
 * Cuerpo de la modificación del perfil. Sin id ni RUT: la empresa sale de la sesión
 * y el RUT queda como está guardado.
 */
@Getter
@Setter
public class CompanyProfileData implements Serializable {

    private static final long serialVersionUID = 1L;

    private String name;
    private String publicName;
    private String registrationNumber;
    private String address;
}
