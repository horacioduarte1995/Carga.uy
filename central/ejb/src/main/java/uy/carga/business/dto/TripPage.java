package uy.carga.business.dto;

import java.util.List;

public class TripPage {

    private final List<TripSummary> trips;
    private final long total;
    private final int page;
    private final int size;

    public TripPage(List<TripSummary> trips, long total, int page, int size) {
        this.trips = trips;
        this.total = total;
        this.page = page;
        this.size = size;
    }

    public List<TripSummary> getViajes() {
        return trips;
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
