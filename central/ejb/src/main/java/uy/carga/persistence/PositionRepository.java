package uy.carga.persistence;

import uy.carga.domain.Position;

public interface PositionRepository {
    boolean save (Position position);
}
