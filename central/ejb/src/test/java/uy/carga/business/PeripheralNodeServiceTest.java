package uy.carga.business;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.junit.jupiter.api.Test;
import uy.carga.business.dto.PeripheralNodeView;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.PeripheralNode;
import uy.carga.domain.PeripheralNodeKind;
import uy.carga.domain.UserRole;
import uy.carga.persistence.PeripheralNodeDaoLocal;

class PeripheralNodeServiceTest {

    private static final Actor ADMIN = new Actor("admin", UserRole.ADMIN, null);
    private static final Actor AUTHORITY = new Actor("autoridad", UserRole.AUTHORITY, null);

    private final MemoryDao dao = new MemoryDao();
    private final PeripheralNodeServiceBean service = service(dao);

    @Test
    void onlyAnAdministratorManagesNodes() {
        assertThrows(AccessDeniedException.class, () -> service.list(AUTHORITY));
        assertThrows(AccessDeniedException.class,
                () -> service.create(AUTHORITY, "BALANZA", "Norte", "http://balanza:8080", "clave", true));
        assertTrue(dao.nodes.isEmpty());
    }

    @Test
    void aScaleNeedsAKeyToStayEnabled() {
        BusinessException error = assertThrows(BusinessException.class,
                () -> service.create(ADMIN, "BALANZA", "Norte", "http://balanza:8080", "  ", true));
        assertEquals("La balanza habilitada necesita una clave.", error.getMessage());
    }

    @Test
    void anEmptyKeyOnUpdateKeepsThePreviousOne() throws Exception {
        PeripheralNodeView created = service.create(ADMIN, "BALANZA", "Norte", "http://balanza:8080", "clave", true);

        PeripheralNodeView updated = service.update(ADMIN, created.id(), "Norte", "http://balanza:9090", "", true);

        assertEquals("http://balanza:9090", updated.baseUrl());
        assertEquals("clave", updated.apiKey());
        assertEquals("http://balanza:9090", service.weighingSettings().baseUrl().toString());
        assertEquals("clave", service.weighingSettings().apiKey());
    }

    @Test
    void withoutNodesTheWeighingCallKeepsTheEnvironment() {
        assertNull(service.weighingSettings());
    }

    @Test
    void aDisabledScaleIsNotTheOneInUse() throws Exception {
        service.create(ADMIN, "BALANZA", "Norte", "http://balanza:8080", "clave", false);

        assertNull(service.weighingSettings().apiKey());
    }

    private static PeripheralNodeServiceBean service(PeripheralNodeDaoLocal dao) {
        try {
            PeripheralNodeServiceBean service = new PeripheralNodeServiceBean();
            Field field = PeripheralNodeServiceBean.class.getDeclaredField("dao");
            field.setAccessible(true);
            field.set(service, dao);
            return service;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static final class MemoryDao implements PeripheralNodeDaoLocal {

        private final List<PeripheralNode> nodes = new ArrayList<>();
        private long nextId = 1;

        @Override
        public List<PeripheralNode> list() {
            return nodes.stream()
                    .sorted(Comparator.comparing(PeripheralNode::getKind).thenComparing(PeripheralNode::getName))
                    .toList();
        }

        @Override
        public PeripheralNode find(Long id) {
            return nodes.stream().filter(node -> node.getId().equals(id)).findFirst().orElse(null);
        }

        @Override
        public PeripheralNode save(PeripheralNode node) {
            if (node.getId() == null) {
                node.setId(nextId++);
                nodes.add(node);
                return node;
            }
            return node;
        }

        @Override
        public void delete(PeripheralNode node) {
            nodes.removeIf(current -> current.getId().equals(node.getId()));
        }

        @Override
        public long count() {
            return nodes.size();
        }

        @Override
        public PeripheralNode firstEnabled(PeripheralNodeKind kind) {
            return nodes.stream()
                    .filter(node -> node.getKind() == kind && node.isEnabled())
                    .min(Comparator.comparing(PeripheralNode::getId))
                    .orElse(null);
        }
    }
}
