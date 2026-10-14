package uy.carga.business;

import jakarta.ejb.Remote;
import java.util.List;
import uy.carga.business.dto.CrearGuiaRequest;
import uy.carga.business.exception.NegocioException;
import uy.carga.domain.Chofer;
import uy.carga.domain.Guia;
import uy.carga.domain.Rubro;
import uy.carga.domain.TipoCarga;
import uy.carga.domain.Vehiculo;

@Remote
public interface GuiaServiceRemote {

    Guia crearGuia(Long empresaId, String usuario, CrearGuiaRequest request) throws NegocioException;

    Guia asignarVehiculoYChofer(Long guiaId, Long vehiculoId, Long choferId) throws NegocioException;

    List<Guia> listarPorEmpresa(Long empresaId);

    Guia obtener(Long guiaId) throws NegocioException;

    List<Rubro> listarRubros();

    List<TipoCarga> listarTiposCarga();

    List<Vehiculo> listarVehiculosHabilitados(Long empresaId, Long guiaId) throws NegocioException;

    List<Chofer> listarChoferes(Long empresaId);
}
