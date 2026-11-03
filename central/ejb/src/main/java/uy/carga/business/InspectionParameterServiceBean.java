package uy.carga.business;

import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import java.time.Instant;
import java.util.logging.Logger;
import uy.carga.business.dto.InspectionParametersView;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.InspectionParameter;
import uy.carga.domain.UserRole;
import uy.carga.persistence.InspectionParameterDaoLocal;

/**
 * Parámetros de fiscalización que el administrador cambia sin redesplegar (RF-14, AC025). Los
 * guarda en la fila única de inspection_parameter, de donde los leen el motor del CUC-02 en cada
 * hecho y el CUC-03 al notificar.
 *
 * Los rangos dejan afuera lo que no tiene sentido: una tolerancia de exceso del 100 % deja
 * cargar el doble, y menos de 50 m de desvío confunde el error del GPS con un desvío.
 */
@Stateless
public class InspectionParameterServiceBean implements InspectionParameterServiceLocal {

    static final int MIN_DAYS = 1;
    static final int MAX_DAYS = 60;
    static final double MAX_EXCESS_PERCENT = 50;
    static final double MIN_ROUTE_METERS = 50;
    static final double MAX_ROUTE_METERS = 50_000;

    private static final Logger LOG = Logger.getLogger(InspectionParameterServiceBean.class.getName());

    @EJB
    private InspectionParameterDaoLocal dao;

    @Override
    public InspectionParametersView get(Actor actor) throws AccessDeniedException {
        requireAdmin(actor);
        InspectionParameter parameter = dao.find();
        return view(parameter == null ? withDefaults() : parameter);
    }

    @Override
    public InspectionParametersView update(Actor actor, Integer defenseDeadlineDays, Double excessWeightTolerancePercent,
                                           Double routeDeviationToleranceMeters)
            throws AccessDeniedException, BusinessException {
        requireAdmin(actor);
        validate(defenseDeadlineDays, excessWeightTolerancePercent, routeDeviationToleranceMeters);

        InspectionParameter parameter = dao.find();
        if (parameter == null) {
            parameter = withDefaults();
        }
        String before = describe(parameter);
        parameter.setDefenseDeadlineDays(defenseDeadlineDays);
        parameter.setExcessWeightTolerancePercent(excessWeightTolerancePercent);
        parameter.setRouteDeviationToleranceMeters(routeDeviationToleranceMeters);
        parameter.setUpdatedBy(actor.getUserId());
        parameter.setUpdatedAt(Instant.now());
        InspectionParameter saved = dao.save(parameter);
        LOG.info("inspection parameters changed by " + actor.getUserId() + ": " + before + " -> " + describe(saved));
        return view(saved);
    }

    static void validate(Integer days, Double excessPercent, Double routeMeters) throws BusinessException {
        if (days == null || excessPercent == null || routeMeters == null) {
            throw new BusinessException("Faltan parámetros: plazo de descargo, tolerancia de exceso de carga y de desvío de ruta.");
        }
        if (days < MIN_DAYS || days > MAX_DAYS) {
            throw new BusinessException("El plazo de descargo tiene que estar entre " + MIN_DAYS + " y " + MAX_DAYS + " días.");
        }
        if (excessPercent.isNaN() || excessPercent < 0 || excessPercent > MAX_EXCESS_PERCENT) {
            throw new BusinessException("La tolerancia de exceso de carga tiene que estar entre 0 y "
                    + (int) MAX_EXCESS_PERCENT + " %.");
        }
        if (routeMeters.isNaN() || routeMeters < MIN_ROUTE_METERS || routeMeters > MAX_ROUTE_METERS) {
            throw new BusinessException("La tolerancia de desvío de ruta tiene que estar entre " + (int) MIN_ROUTE_METERS
                    + " y " + (int) MAX_ROUTE_METERS + " metros.");
        }
    }

    private static InspectionParameter withDefaults() {
        InspectionParameter parameter = new InspectionParameter();
        parameter.setId(InspectionParameter.ID);
        parameter.setDefenseDeadlineDays(InspectionParameter.DEFAULT_DEFENSE_DEADLINE_DAYS);
        return parameter;
    }

    private static InspectionParametersView view(InspectionParameter parameter) {
        return new InspectionParametersView(parameter.getDefenseDeadlineDays(),
                parameter.getExcessWeightTolerancePercent(), parameter.getRouteDeviationToleranceMeters(),
                parameter.getUpdatedBy(), parameter.getUpdatedAt());
    }

    private static String describe(InspectionParameter parameter) {
        return "plazo " + parameter.getDefenseDeadlineDays() + " días, exceso "
                + parameter.getExcessWeightTolerancePercent() + " %, desvío "
                + parameter.getRouteDeviationToleranceMeters() + " m";
    }

    private static void requireAdmin(Actor actor) throws AccessDeniedException {
        if (actor == null || actor.getRole() != UserRole.ADMIN) {
            throw new AccessDeniedException("Solo un administrador puede ver y cambiar los parámetros de fiscalización.");
        }
    }
}
