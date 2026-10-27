package uy.carga.business;

import jakarta.ejb.Local;
import java.util.List;
import uy.carga.business.dto.VehicleData;
import uy.carga.business.dto.VehicleView;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;

@Local
public interface VehicleServiceLocal {

    List<VehicleView> list(Actor actor) throws AccessDeniedException;

    VehicleView get(Actor actor, Long id) throws AccessDeniedException, BusinessException;

    VehicleView create(Actor actor, VehicleData data) throws AccessDeniedException, BusinessException;

    VehicleView update(Actor actor, Long id, VehicleData data) throws AccessDeniedException, BusinessException;

    void delete(Actor actor, Long id) throws AccessDeniedException, BusinessException;
}
