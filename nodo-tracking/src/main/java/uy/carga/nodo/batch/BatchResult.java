package uy.carga.nodo.batch;

import uy.carga.nodo.domain.PositionEvent;

import java.util.List;

public record BatchResult(List<PositionEvent> accepted, List<Rejection> rejected) { }
