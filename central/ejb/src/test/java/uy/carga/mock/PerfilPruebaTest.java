package uy.carga.mock;

import org.junit.jupiter.api.Test;
import uy.carga.domain.RolUsuario;
import uy.carga.mock.PerfilPrueba.EmpresaPrueba;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class PerfilPruebaTest {

    @Test
    void reconoceLosCuatroPerfilesDelLoginDePrueba() {
        assertEquals(RolUsuario.FUNCIONARIO, PerfilPrueba.de("funcionario").getRol());
        assertEquals(EmpresaPrueba.NINGUNA, PerfilPrueba.de("funcionario").getEmpresa());

        assertEquals(RolUsuario.CIUDADANO, PerfilPrueba.de("ciudadano-a").getRol());
        assertEquals(EmpresaPrueba.A, PerfilPrueba.de("ciudadano-a").getEmpresa());

        assertEquals(RolUsuario.CIUDADANO, PerfilPrueba.de("ciudadano-b").getRol());
        assertEquals(EmpresaPrueba.B, PerfilPrueba.de("ciudadano-b").getEmpresa());

        assertEquals(RolUsuario.CHOFER, PerfilPrueba.de("chofer").getRol());
        assertEquals(EmpresaPrueba.A, PerfilPrueba.de("chofer").getEmpresa());
    }

    @Test
    void unNombreDesconocidoNoEligePerfil() {
        assertNull(PerfilPrueba.de(null));
        assertNull(PerfilPrueba.de(""));
        assertNull(PerfilPrueba.de("admin"));
    }
}
