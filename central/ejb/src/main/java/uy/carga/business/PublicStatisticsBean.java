package uy.carga.business;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.math.BigDecimal;
import java.time.LocalDate;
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
    public PublicStatisticsView statistics(String industry, String cargoType, String period) {
        PublicPeriod window = PublicPeriod.resolve(period, LocalDate.now(PublicPeriod.URUGUAY));
        PublicStatisticsView aggregated = PublicAggregate.of(contributions(window), industry, cargoType, window);
        return new PublicStatisticsView(aggregated.threshold(), aggregated.industry(), aggregated.cargoType(),
                aggregated.published(), aggregated.byIndustry(), aggregated.byCargo(), names("Industry"),
                names("CargoType"), aggregated.period(), aggregated.grain(), aggregated.from(), aggregated.to(),
                aggregated.byTime());
    }

    private List<PublicAggregate.Contribution> contributions(PublicPeriod window) {
        List<?> rows = em.createQuery("select i.name, ct.name, c.id, w.tripDate, count(w), sum(w.volume) "
                + "from Waybill w join w.industry i join w.cargoType ct join w.company c "
                + "where w.tripDate >= :from and w.tripDate <= :to "
                + "group by i.name, ct.name, c.id, w.tripDate")
                .setParameter("from", window.from())
                .setParameter("to", window.to())
                .getResultList();
        List<PublicAggregate.Contribution> contributions = new ArrayList<>();
        for (Object row : rows) {
            Object[] columns = (Object[]) row;
            contributions.add(new PublicAggregate.Contribution((String) columns[0], (String) columns[1],
                    (Long) columns[2], (Long) columns[4], (BigDecimal) columns[5], (LocalDate) columns[3]));
        }
        return contributions;
    }

    private List<String> names(String entity) {
        return em.createQuery("select e.name from " + entity + " e order by e.name", String.class).getResultList();
    }
}
