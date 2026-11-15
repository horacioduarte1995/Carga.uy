package uy.carga.business.dto;

import java.util.List;

public class WeighingPage {

    private final List<WeighingView> weighings;
    private final long total;
    private final int page;
    private final int size;

    public WeighingPage(List<WeighingView> weighings, long total, int page, int size) {
        this.weighings = weighings;
        this.total = total;
        this.page = page;
        this.size = size;
    }

    public List<WeighingView> getPesajes() {
        return weighings;
    }

    public long getTotal() {
        return total;
    }

    public int getPagina() {
        return page;
    }

    public int getTamano() {
        return size;
    }
}
