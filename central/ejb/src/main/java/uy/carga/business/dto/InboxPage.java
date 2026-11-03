package uy.carga.business.dto;

import jakarta.json.bind.annotation.JsonbProperty;
import java.util.List;

/**
 * Casos de la pestaña pedida y los dos contadores. Los contadores respetan tipo y empresa,
 * no el estado elegido dentro de la pestaña.
 */
public class InboxPage {

    private final List<CaseSummary> cases;
    private final long bandeja;
    private final long resueltos;

    public InboxPage(List<CaseSummary> cases, long bandeja, long resueltos) {
        this.cases = cases;
        this.bandeja = bandeja;
        this.resueltos = resueltos;
    }

    @JsonbProperty("casos")
    public List<CaseSummary> getCases() {
        return cases;
    }

    public long getBandeja() {
        return bandeja;
    }

    public long getResueltos() {
        return resueltos;
    }
}
