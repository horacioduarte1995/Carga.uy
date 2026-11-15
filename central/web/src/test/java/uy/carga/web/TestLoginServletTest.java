package uy.carga.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiFunction;
import org.junit.jupiter.api.Test;
import uy.carga.mock.SessionUser;
import uy.carga.mock.TestLoginLocal;

class TestLoginServletTest {

    @Test
    void absentVariableResponds404AndDoesNothing() throws Exception {
        TestLoginServlet servlet = servlet(null);
        RecordingResponse get = new RecordingResponse();
        servlet.doGet(request("funcionario"), get.asResponse());
        RecordingResponse post = new RecordingResponse();
        servlet.doPost(request("funcionario"), post.asResponse());

        assertEquals(404, get.status);
        assertEquals(404, post.status);
        assertFalse(get.wroteBody);
        assertFalse(post.wroteBody);
    }

    @Test
    void trueFollowsTheNormalSignIn() throws Exception {
        TestLoginServlet servlet = servlet("true");
        RecordingResponse get = new RecordingResponse();
        servlet.doGet(request("funcionario"), get.asResponse());
        RecordingResponse post = new RecordingResponse();
        servlet.doPost(request("ciudadano-a"), post.asResponse());

        assertEquals(200, get.status);
        assertEquals(200, post.status);
        assertTrue(get.body().contains("\"usuarioId\":\"dev-funcionario\""));
        assertTrue(get.body().contains("\"rol\":\"OFFICIAL\""));
        assertTrue(post.body().contains("\"usuarioId\":\"dev-ciudadano-a\""));
        assertTrue(post.body().contains("\"rol\":\"CITIZEN\""));
    }

    private static TestLoginServlet servlet(String flag) {
        try {
            FlaggedServlet servlet = new FlaggedServlet(flag);
            Field field = TestLoginServlet.class.getDeclaredField("testLogin");
            field.setAccessible(true);
            field.set(servlet, login());
            return servlet;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static TestLoginLocal login() {
        return fake(TestLoginLocal.class, (method, args) -> {
            if (!"signIn".equals(method)) {
                return null;
            }
            String perfil = (String) args[0];
            if ("ciudadano-a".equals(perfil)) {
                return new SessionUser(2L, "dev-ciudadano-a", "Ciudadano", null, null, "CITIZEN", 9L, "A");
            }
            return new SessionUser(1L, "dev-funcionario", "Funcionario", null, null, "OFFICIAL", null, null);
        });
    }

    private static HttpServletRequest request(String perfil) {
        Map<String, Object> attributes = new HashMap<>();
        HttpSession session = fake(HttpSession.class, (method, args) -> switch (method) {
            case "setAttribute" -> {
                attributes.put((String) args[0], args[1]);
                yield null;
            }
            case "getAttribute" -> attributes.get(args[0]);
            case "removeAttribute" -> {
                attributes.remove(args[0]);
                yield null;
            }
            default -> null;
        });
        return fake(HttpServletRequest.class, (method, args) -> switch (method) {
            case "getParameter" -> perfil;
            case "getSession" -> session;
            case "changeSessionId" -> "rotated";
            default -> null;
        });
    }

    @SuppressWarnings("unchecked")
    private static <T> T fake(Class<T> type, BiFunction<String, Object[], Object> answer) {
        return (T) Proxy.newProxyInstance(
                type.getClassLoader(), new Class<?>[] {type},
                (proxy, method, args) -> answer.apply(method.getName(), args));
    }

    /** La variable no se puede fijar en el proceso: el servlet lee este valor. */
    private static final class FlaggedServlet extends TestLoginServlet {

        private final String flag;

        private FlaggedServlet(String flag) {
            this.flag = flag;
        }

        @Override
        String environment(String name) {
            return "DEV_LOGIN_ENABLED".equals(name) ? flag : null;
        }
    }

    private static final class RecordingResponse {

        private int status = -1;
        private boolean wroteBody;
        private final StringWriter body = new StringWriter();
        private final PrintWriter writer = new PrintWriter(body);

        private String body() {
            writer.flush();
            return body.toString();
        }

        private HttpServletResponse asResponse() {
            return fake(HttpServletResponse.class, (method, args) -> {
                switch (method) {
                    case "sendError" -> status = (Integer) args[0];
                    case "setStatus" -> status = (Integer) args[0];
                    case "getWriter" -> {
                        wroteBody = true;
                        return writer;
                    }
                    default -> {
                    }
                }
                return null;
            });
        }
    }
}
