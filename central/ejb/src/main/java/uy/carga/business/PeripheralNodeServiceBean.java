package uy.carga.business;

import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.logging.Logger;
import uy.carga.business.dto.PeripheralNodeView;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.PeripheralNode;
import uy.carga.domain.PeripheralNodeKind;
import uy.carga.domain.UserRole;
import uy.carga.integration.weighing.WeighingNodeSettings;
import uy.carga.persistence.PeripheralNodeDaoLocal;

@Stateless
public class PeripheralNodeServiceBean implements PeripheralNodeServiceLocal {

    private static final Logger LOG = Logger.getLogger(PeripheralNodeServiceBean.class.getName());
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(35);

    @EJB
    private PeripheralNodeDaoLocal dao;

    @Override
    public List<PeripheralNodeView> list(Actor actor) throws AccessDeniedException {
        requireAdmin(actor);
        return dao.list().stream().map(PeripheralNodeServiceBean::view).toList();
    }

    @Override
    public PeripheralNodeView create(Actor actor, String kind, String name, String baseUrl, String apiKey, boolean enabled)
            throws AccessDeniedException, BusinessException {
        requireAdmin(actor);
        PeripheralNode node = new PeripheralNode();
        node.setKind(kind(kind));
        apply(node, name, baseUrl, apiKey, enabled, true);
        touch(node, actor);
        PeripheralNode saved = dao.save(node);
        LOG.info("peripheral node created by " + actor.getUserId() + ": " + saved.getKind() + " " + saved.getName());
        return view(saved);
    }

    @Override
    public PeripheralNodeView update(Actor actor, Long id, String name, String baseUrl, String apiKey, boolean enabled)
            throws AccessDeniedException, BusinessException {
        requireAdmin(actor);
        PeripheralNode node = required(id);
        apply(node, name, baseUrl, apiKey, enabled, false);
        touch(node, actor);
        PeripheralNode saved = dao.save(node);
        LOG.info("peripheral node updated by " + actor.getUserId() + ": " + saved.getId() + " " + saved.getName());
        return view(saved);
    }

    @Override
    public void delete(Actor actor, Long id) throws AccessDeniedException, BusinessException {
        requireAdmin(actor);
        PeripheralNode node = required(id);
        dao.delete(node);
        LOG.info("peripheral node deleted by " + actor.getUserId() + ": " + node.getId() + " " + node.getName());
    }

    @Override
    public WeighingNodeSettings weighingSettings() {
        if (dao.count() == 0) {
            return null;
        }
        PeripheralNode node = dao.firstEnabled(PeripheralNodeKind.BALANZA);
        if (node == null) {
            return new WeighingNodeSettings(URI.create("http://weighing-node:8080"), null, REQUEST_TIMEOUT);
        }
        return new WeighingNodeSettings(URI.create(node.getBaseUrl()), node.getApiKey(), REQUEST_TIMEOUT);
    }

    private PeripheralNode required(Long id) throws BusinessException {
        PeripheralNode node = dao.find(id);
        if (node == null) {
            throw new BusinessException("El nodo no existe.");
        }
        return node;
    }

    private static void apply(PeripheralNode node, String name, String baseUrl, String apiKey, boolean enabled,
                              boolean creating) throws BusinessException {
        node.setName(requiredText(name, "El nombre es obligatorio.", 100));
        node.setBaseUrl(url(baseUrl));
        String key = blankToNull(apiKey);
        if (key == null && !creating) {
            key = node.getApiKey();
        }
        if (key != null && key.length() > 200) {
            throw new BusinessException("La clave admite hasta 200 caracteres.");
        }
        if (node.getKind() == PeripheralNodeKind.BALANZA && enabled && key == null) {
            throw new BusinessException("La balanza habilitada necesita una clave.");
        }
        node.setApiKey(key);
        node.setEnabled(enabled);
    }

    private static String url(String value) throws BusinessException {
        String text = requiredText(value, "La URL es obligatoria.", 300);
        URI uri;
        try {
            uri = URI.create(text);
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("La URL no es válida.");
        }
        String scheme = uri.getScheme();
        if (uri.getHost() == null || (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme))) {
            throw new BusinessException("La URL tiene que ser http o https.");
        }
        return text;
    }

    private static PeripheralNodeKind kind(String value) throws BusinessException {
        if (value == null || value.isBlank()) {
            throw new BusinessException("Tenés que indicar el tipo de nodo.");
        }
        try {
            return PeripheralNodeKind.valueOf(value.trim());
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("El tipo tiene que ser BALANZA o TRACKING.");
        }
    }

    private static void touch(PeripheralNode node, Actor actor) {
        node.setUpdatedBy(actor.getUserId());
        node.setUpdatedAt(Instant.now());
    }

    private static void requireAdmin(Actor actor) throws AccessDeniedException {
        if (actor == null || actor.getRole() != UserRole.ADMIN) {
            throw new AccessDeniedException("Solo un administrador puede gestionar los nodos periféricos.");
        }
    }

    private static String requiredText(String value, String message, int max) throws BusinessException {
        if (value == null || value.isBlank()) {
            throw new BusinessException(message);
        }
        String trimmed = value.trim();
        if (trimmed.length() > max) {
            throw new BusinessException(message);
        }
        return trimmed;
    }

    private static String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private static PeripheralNodeView view(PeripheralNode node) {
        return new PeripheralNodeView(node.getId(), node.getKind().name(), node.getName(), node.getBaseUrl(),
                node.getApiKey(), node.isEnabled());
    }
}
