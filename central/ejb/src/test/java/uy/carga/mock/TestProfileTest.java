package uy.carga.mock;

import org.junit.jupiter.api.Test;
import uy.carga.domain.RolUsuario;
import uy.carga.mock.TestProfile.TestCompany;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class TestProfileTest {

    @Test
    void reconoceLosCuatroPerfilesDelLoginDePrueba() {
        assertEquals(RolUsuario.FUNCIONARIO, TestProfile.from("funcionario").getRole());
        assertEquals(TestCompany.NONE, TestProfile.from("funcionario").getCompany());

        assertEquals(RolUsuario.CIUDADANO, TestProfile.from("ciudadano-a").getRole());
        assertEquals(TestCompany.A, TestProfile.from("ciudadano-a").getCompany());

        assertEquals(RolUsuario.CIUDADANO, TestProfile.from("ciudadano-b").getRole());
        assertEquals(TestCompany.B, TestProfile.from("ciudadano-b").getCompany());

        assertEquals(RolUsuario.CHOFER, TestProfile.from("chofer").getRole());
        assertEquals(TestCompany.A, TestProfile.from("chofer").getCompany());
    }

    @Test
    void unNombreDesconocidoNoEligePerfil() {
        assertNull(TestProfile.from(null));
        assertNull(TestProfile.from(""));
        assertNull(TestProfile.from("admin"));
    }
}
