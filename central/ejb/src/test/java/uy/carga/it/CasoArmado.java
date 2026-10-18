package uy.carga.it;

import java.io.Serializable;

public record CasoArmado(Long id, Long version, Long empresaId) implements Serializable {
}
