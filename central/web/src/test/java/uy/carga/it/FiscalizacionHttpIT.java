package uy.carga.it;

import jakarta.ws.rs.core.MediaType;
import java.io.File;
import java.net.CookieManager;
import java.net.URI;
import java.net.URL;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.jboss.arquillian.container.test.api.Deployment;
import org.jboss.arquillian.junit5.ArquillianExtension;
import org.jboss.shrinkwrap.api.Archive;
import org.jboss.shrinkwrap.api.ShrinkWrap;
import org.jboss.shrinkwrap.api.importer.ZipImporter;
import org.jboss.shrinkwrap.api.spec.EnterpriseArchive;
import org.jboss.shrinkwrap.api.spec.JavaArchive;
import org.jboss.shrinkwrap.api.spec.WebArchive;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.jboss.arquillian.test.api.ArquillianResource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * El filtro y el recurso, contra el EAR desplegado.
 * El nombre {@code central.ear} coincide con el módulo que declara el WAR.
 */
@ExtendWith(ArquillianExtension.class)
class FiscalizacionHttpIT {

    private static final String RESOLUCION = """
            {"decision":"CONFIRMAR","fundamento":"Fundamento de prueba suficiente.","version":1,\
            "usuarioId":"dev-funcionario","rol":"FUNCIONARIO","empresaId":1}""";

    @ArquillianResource
    private URL base;

    @Deployment
    static Archive<?> despliegue() {
        EnterpriseArchive ear = ShrinkWrap.create(EnterpriseArchive.class, "central.ear");
        File ejb = new File("../ejb/target/central-ejb.jar");
        ear.addAsModule(ShrinkWrap.create(ZipImporter.class, "central-ejb.jar")
                .importFrom(ejb)
                .as(JavaArchive.class));
        File warFile = new File("./target/central-web.war");
        if (!warFile.isFile()) {
            throw new IllegalStateException("No está " + warFile.getAbsolutePath());
        }
        WebArchive war = ShrinkWrap.create(ZipImporter.class, "central-web.war")
                .importFrom(warFile)
                .as(WebArchive.class);
        war.addPackage(FiscalizacionHttpIT.class.getPackage());
        ear.addAsModule(war);
        return ear;
    }

    @Test
    void sinSesionResponde401AunqueElBodyTraigaUnActor() throws Exception {
        HttpResponse<String> bandeja = cliente().send(
                HttpRequest.newBuilder(uri("api/fiscalizacion/bandeja")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(401, bandeja.statusCode());
        assertTrue(bandeja.body().contains("NO_AUTENTICADO"));

        HttpResponse<String> resolucion = cliente().send(
                HttpRequest.newBuilder(uri("api/fiscalizacion/casos/1/resolucion"))
                        .header("Content-Type", MediaType.APPLICATION_JSON)
                        .header("X-Rol", "FUNCIONARIO")
                        .header("X-Usuario-Id", "dev-funcionario")
                        .POST(HttpRequest.BodyPublishers.ofString(RESOLUCION))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(401, resolucion.statusCode());
        assertTrue(resolucion.body().contains("NO_AUTENTICADO"));
    }

    @Test
    void laSesionMandaYElActorDelPedidoSeIgnora() throws Exception {
        HttpClient cliente = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
        HttpResponse<String> login = cliente.send(
                HttpRequest.newBuilder(uri("dev/login?perfil=ciudadano-a")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, login.statusCode(), login.body());

        HttpResponse<String> resolucion = cliente.send(
                HttpRequest.newBuilder(uri("api/fiscalizacion/casos/1/resolucion"))
                        .header("Content-Type", MediaType.APPLICATION_JSON)
                        .header("X-Rol", "FUNCIONARIO")
                        .header("X-Usuario-Id", "dev-funcionario")
                        .POST(HttpRequest.BodyPublishers.ofString(RESOLUCION))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(403, resolucion.statusCode(), resolucion.body());
        assertTrue(resolucion.body().contains("NO_AUTORIZADO"));
    }

    private HttpClient cliente() {
        return HttpClient.newHttpClient();
    }

    private URI uri(String path) {
        String raiz = base.toString();
        if (!raiz.endsWith("/")) {
            raiz = raiz + "/";
        }
        return URI.create(raiz + path);
    }
}
