package uy.carga.business;

import jakarta.ejb.Local;
import java.util.Optional;
import uy.carga.business.dto.TripDetail;
import uy.carga.business.dto.TripPage;
import uy.carga.business.dto.WeighingPage;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;

@Local
public interface TripMonitorServiceLocal {

    TripPage list(Actor actor, String status, String from, String to, String companyId, String licensePlate,
                  String page, String size) throws AccessDeniedException, BusinessException;

    Optional<TripDetail> detail(Actor actor, Long waybillId) throws AccessDeniedException;

    WeighingPage weighings(Actor actor, String from, String to, String licensePlate, String page, String size)
            throws AccessDeniedException, BusinessException;
}
