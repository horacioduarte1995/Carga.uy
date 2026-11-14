package uy.carga.business;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import uy.carga.business.dto.PublicStatisticsView;

/**
 * Arma el listado público desde las guías. La consulta trae el id de empresa solo para contar
 * distintas; {@link PublicAggregate} lo descarta antes de armar la respuesta.
 */
@Stateless
public class PublicStatisticsBean implements PublicStatisticsLocal {

    @PersistenceContext(unitName = "centralPersistenceUnit")
    private EntityManager em;

    @Override
    public PublicStatisticsView statistics(String industry, String cargoType) {
        PublicStatisticsView aggregated = PublicAggregate.of(contributions(), industry, cargoType);
        return new PublicStatisticsView(aggregated.threshold(), aggregated.industry(), aggregated.cargoType(),
                aggregated.published(), aggregated.byIndustry(), aggregated.byCargo(), names("Industry"),
                names("CargoType"));
    }

    private List<PublicAggregate.Contribution> contributions() {
        List<?> rows = em.createQuery("select i.name, ct.name, c.id, count(w), sum(w.volume) "
                + "from Waybill w join w.industry i join w.cargoType ct join w.company c "
                + "group by i.name, ct.name, c.id").getResultList();
        List<PublicAggregate.Contribution> contributions = new ArrayList<>();
        for (Object row : rows) {
            Object[] columns = (Object[]) row;
            contributions.add(new PublicAggregate.Contribution((String) columns[0], (String) columns[1],
                    (Long) columns[2], (Long) columns[3], (BigDecimal) columns[4]));
        }
        return contributions;
    }

    private List<String> names(String entity) {
        return em.createQuery("select e.name from " + entity + " e order by e.name", String.class).getResultList();
    }
}
