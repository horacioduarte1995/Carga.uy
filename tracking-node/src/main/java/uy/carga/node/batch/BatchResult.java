package uy.carga.node.batch;

import uy.carga.node.domain.PositionEvent;

import java.util.List;

public record BatchResult(List<PositionEvent> accepted, List<Rejection> rejected) { }
