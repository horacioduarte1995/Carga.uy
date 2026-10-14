package uy.carga.business;

import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import uy.carga.business.dto.CrearGuiaRequest;
import uy.carga.business.exception.NegocioException;
import uy.carga.domain.Chofer;
import uy.carga.domain.Empresa;
import uy.carga.domain.EstadoGuia;
import uy.carga.domain.Guia;
import uy.carga.domain.Rubro;
import uy.carga.domain.TipoCarga;
import uy.carga.domain.Vehiculo;
import uy.carga.persistence.CatalogoDaoLocal;
import uy.carga.persistence.GuiaDaoLocal;

@Stateless
public class GuiaServiceBean implements GuiaServiceLocal, GuiaServiceRemote {

    @EJB
    private GuiaDaoLocal guiaDao;

    @EJB
    private CatalogoDaoLocal catalogoDao;

    @Override
    public Guia crearGuia(Long empresaId, String usuario, CrearGuiaRequest request) throws NegocioException {
        validarRequest(request);

        Empresa empresa = catalogoDao.findEmpresa(empresaId);
        if (empresa == null) {
            throw new NegocioException("Empresa no encontrada.");
        }

        Rubro rubro = catalogoDao.findRubro(request.getRubroId());
        if (rubro == null) {
            throw new NegocioException("Rubro inexistente en el catalogo.");
        }

        TipoCarga tipoCarga = catalogoDao.findTipoCarga(request.getTipoCargaId());
        if (tipoCarga == null) {
            throw new NegocioException("Tipo de carga inexistente en el catalogo.");
        }

        Guia guia = new Guia();
        guia.setEmpresa(empresa);
        guia.setRubro(rubro);
        guia.setTipoCarga(tipoCarga);
        guia.setVolumen(request.getVolumen());
        guia.setFechaViaje(request.getFechaViaje());
        guia.setOrigen(request.getOrigen().trim());
        guia.setDestino(request.getDestino().trim());
        guia.setEstado(EstadoGuia.PENDIENTE_ASIGNACION);
        guia.setUsuarioCreacion(usuario);
        guia.setFechaCreacion(LocalDateTime.now());

        return guiaDao.guardar(guia);
    }

    @Override
    public Guia asignarVehiculoYChofer(Long guiaId, Long vehiculoId, Long choferId) throws NegocioException {
        Guia guia = guiaDao.find(guiaId);
        if (guia == null) {
            throw new NegocioException("Guia no encontrada.");
        }
        if (guia.getEstado() != EstadoGuia.PENDIENTE_ASIGNACION) {
            throw new NegocioException("La guia no esta pendiente de asignacion.");
        }

        Vehiculo vehiculo = catalogoDao.findVehiculo(vehiculoId);
        if (vehiculo == null || !vehiculo.getEmpresa().getId().equals(guia.getEmpresa().getId())) {
            throw new NegocioException("Vehiculo no pertenece a la empresa de la guia.");
        }
        if (!vehiculo.habilitadoParaFecha(guia.getFechaViaje())) {
            throw new NegocioException("El vehiculo no tiene PNC e ITV vigentes a la fecha del viaje.");
        }

        Chofer chofer = catalogoDao.findChofer(choferId);
        if (chofer == null || !chofer.getEmpresa().getId().equals(guia.getEmpresa().getId())) {
            throw new NegocioException("Chofer no pertenece a la empresa de la guia.");
        }

        guia.setVehiculo(vehiculo);
        guia.setChofer(chofer);
        guia.setEstado(EstadoGuia.ASIGNADA);

        // Mock: en el futuro aqui se notifica al componente movil del chofer.
        return guiaDao.actualizar(guia);
    }

    @Override
    public List<Guia> listarPorEmpresa(Long empresaId) {
        return guiaDao.listarPorEmpresa(empresaId);
    }

    @Override
    public Guia obtener(Long guiaId) throws NegocioException {
        Guia guia = guiaDao.find(guiaId);
        if (guia == null) {
            throw new NegocioException("Guia no encontrada.");
        }
        return guia;
    }

    @Override
    public List<Rubro> listarRubros() {
        return catalogoDao.listarRubros();
    }

    @Override
    public List<TipoCarga> listarTiposCarga() {
        return catalogoDao.listarTiposCarga();
    }

    @Override
    public List<Vehiculo> listarVehiculosHabilitados(Long empresaId, Long guiaId) throws NegocioException {
        Guia guia = obtener(guiaId);
        return catalogoDao.listarVehiculosPorEmpresa(empresaId).stream()
                .filter(v -> v.habilitadoParaFecha(guia.getFechaViaje()))
                .toList();
    }

    @Override
    public List<Chofer> listarChoferes(Long empresaId) {
        return catalogoDao.listarChoferesPorEmpresa(empresaId);
    }

    private void validarRequest(CrearGuiaRequest request) throws NegocioException {
        if (request == null) {
            throw new NegocioException("Datos de la guia requeridos.");
        }
        if (request.getRubroId() == null) {
            throw new NegocioException("Rubro obligatorio.");
        }
        if (request.getTipoCargaId() == null) {
            throw new NegocioException("Tipo de carga obligatorio.");
        }
        if (request.getVolumen() == null || request.getVolumen().compareTo(BigDecimal.ZERO) <= 0) {
            throw new NegocioException("El volumen debe ser mayor a cero.");
        }
        if (request.getFechaViaje() == null) {
            throw new NegocioException("Fecha del viaje obligatoria.");
        }
        if (request.getFechaViaje().isBefore(LocalDate.now())) {
            throw new NegocioException("La fecha del viaje no puede ser anterior a hoy.");
        }
        if (request.getOrigen() == null || request.getOrigen().isBlank()) {
            throw new NegocioException("Origen obligatorio.");
        }
        if (request.getDestino() == null || request.getDestino().isBlank()) {
            throw new NegocioException("Destino obligatorio.");
        }
    }
}
