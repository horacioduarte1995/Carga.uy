package uy.carga.business;

import uy.carga.domain.InspectionCaseStatus;
import uy.carga.domain.ViolationType;

/**
 * Filtros del listado. El estado, si viene, tiene que pertenecer a la pestaña.
 * La empresa nula es "todas".
 */
public record InboxCriteria(
        InboxTab tab, ViolationType type, InspectionCaseStatus status, Long companyId) {

    public InboxCriteria {
        if (tab == null) {
            tab = InboxTab.BANDEJA;
        }
    }
}
