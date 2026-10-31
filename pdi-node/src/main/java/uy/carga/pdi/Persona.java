package uy.carga.pdi;

/**
 * Datos filiatorios del servicio básico. {@code codError} 0 encontrada, 1 inexistente.
 * Cédulas de prueba, no personas reales.
 */
public class Persona {

    public String nroDocumento;
    public String nombre1;
    public String nombre2;
    public String apellido1;
    public String apellido2;
    public String fechaNacimiento;
    public String sexo;
    public String nacionalidad;
    public String lugarNacimiento;
    public int codError;

    static Persona inexistente(String documento) {
        Persona persona = new Persona();
        persona.nroDocumento = documento;
        persona.codError = 1;
        return persona;
    }
}
