package uy.carga.it;

import java.io.Serializable;

public record BuiltCase(Long id, Long version, Long companyId) implements Serializable {
}
