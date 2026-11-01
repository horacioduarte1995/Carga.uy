package uy.carga.business;

import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;
import jakarta.persistence.TypedQuery;
import jakarta.security.enterprise.identitystore.Pbkdf2PasswordHash;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import uy.carga.domain.BackofficeUser;
import uy.carga.domain.LoginEvent;
import uy.carga.domain.UserRole;

/** EntityManager en memoria para las pruebas del backoffice. No habla con la base. */
final class BackofficeMemoria {

    final List<BackofficeUser> usuarios = new ArrayList<>();
    final List<LoginEvent> eventos = new ArrayList<>();
    private long siguienteId = 1;
    private final EntityManager em;

    BackofficeMemoria() {
        this.em = (EntityManager) Proxy.newProxyInstance(
                EntityManager.class.getClassLoader(),
                new Class<?>[] {EntityManager.class},
                (proxy, method, args) -> {
                    if (esObjeto(method.getName(), proxy, args)) {
                        return objeto(method.getName(), proxy, args);
                    }
                    return switch (method.getName()) {
                        case "persist" -> {
                            guardar(args[0]);
                            yield null;
                        }
                        case "flush", "clear" -> null;
                        case "find" -> buscar(args[0], args[1]);
                        case "createQuery" -> consulta((String) args[0]);
                        default -> throw new UnsupportedOperationException(method.getName());
                    };
                });
    }

    void instalar(Object bean) throws Exception {
        Field field = bean.getClass().getDeclaredField("em");
        field.setAccessible(true);
        field.set(bean, em);
    }

    static Pbkdf2PasswordHash hash() {
        return new Pbkdf2PasswordHash() {
            @Override
            public void initialize(Map<String, String> parameters) {
            }

            @Override
            public String generate(char[] password) {
                String claro = new String(password);
                return "PBKDF2WithHmacSHA256:2048:c2FsdA==:"
                        + Base64.getEncoder().encodeToString(claro.getBytes(StandardCharsets.UTF_8));
            }

            @Override
            public boolean verify(char[] password, String hashedPassword) {
                return generate(password).equals(hashedPassword);
            }
        };
    }

    static void passwords(Object bean) throws Exception {
        Field field = bean.getClass().getDeclaredField("passwords");
        field.setAccessible(true);
        field.set(bean, hash());
    }

    private void guardar(Object entity) {
        if (entity instanceof BackofficeUser usuario) {
            if (usuario.getId() == null) {
                asignarId(usuario, siguienteId++);
            }
            if (!usuarios.contains(usuario)) {
                usuarios.add(usuario);
            }
            return;
        }
        if (entity instanceof LoginEvent evento) {
            eventos.add(evento);
        }
    }

    private Object buscar(Object tipo, Object id) {
        if (tipo != BackofficeUser.class || !(id instanceof Long buscado)) {
            return null;
        }
        return usuarios.stream().filter(usuario -> buscado.equals(usuario.getId())).findFirst().orElse(null);
    }

    private Object consulta(String jpql) {
        Map<String, Object> params = new HashMap<>();
        return Proxy.newProxyInstance(
                TypedQuery.class.getClassLoader(),
                new Class<?>[] {TypedQuery.class},
                (proxy, method, args) -> {
                    if (esObjeto(method.getName(), proxy, args)) {
                        return objeto(method.getName(), proxy, args);
                    }
                    return switch (method.getName()) {
                        case "setParameter" -> {
                            if (args[0] instanceof String nombre) {
                                params.put(nombre, args[1]);
                            }
                            yield proxy;
                        }
                        case "getResultList" -> filas(jpql, params);
                        case "getSingleResult" -> {
                            List<?> filas = filas(jpql, params);
                            if (filas.isEmpty()) {
                                throw new NoResultException(jpql);
                            }
                            yield filas.get(0);
                        }
                        default -> throw new UnsupportedOperationException(method.getName());
                    };
                });
    }

    private List<?> filas(String jpql, Map<String, Object> params) {
        if (jpql.contains("COUNT") && jpql.contains("u.role")) {
            UserRole role = (UserRole) params.get("role");
            Long id = (Long) params.get("id");
            long cantidad = usuarios.stream()
                    .filter(usuario -> usuario.getRole() == role && usuario.isActive() && !usuario.getId().equals(id))
                    .count();
            return List.of(cantidad);
        }
        if (jpql.contains("COUNT")) {
            return List.of((long) usuarios.size());
        }
        if (jpql.contains("u.username")) {
            String username = (String) params.get("username");
            return usuarios.stream().filter(usuario -> username.equals(usuario.getUsername())).toList();
        }
        return usuarios.stream()
                .sorted(Comparator.comparing(usuario -> usuario.getUsername() == null ? "" : usuario.getUsername()))
                .toList();
    }

    private static void asignarId(BackofficeUser usuario, long id) {
        try {
            Field field = BackofficeUser.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(usuario, id);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static boolean esObjeto(String nombre, Object proxy, Object[] args) {
        return "toString".equals(nombre) || "hashCode".equals(nombre) || "equals".equals(nombre);
    }

    private static Object objeto(String nombre, Object proxy, Object[] args) {
        return switch (nombre) {
            case "toString" -> proxy.getClass().getName();
            case "hashCode" -> System.identityHashCode(proxy);
            case "equals" -> proxy == args[0];
            default -> null;
        };
    }
}
