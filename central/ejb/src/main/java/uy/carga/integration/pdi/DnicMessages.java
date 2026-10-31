package uy.carga.integration.pdi;

import org.w3c.dom.Document;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.UUID;

/**
 * SOAP 1.1 del Servicio Básico de Información, con el cabezal WS-Addressing que pide la PGE.
 * El WSDL real no es público: la operación y los campos son los que publica AGESIC para la DNIC.
 */
final class DnicMessages {

    static final String ACTION = "http://ws.dnic.gub.uy/obtPersonaPorDoc";

    private DnicMessages() {
    }

    static String request(String nationalId, String to) {
        return """
                <?xml version="1.0" encoding="UTF-8"?>\
                <soap:Envelope xmlns:soap="http://schemas.xmlsoap.org/soap/envelope/" \
                xmlns:wsa="http://www.w3.org/2005/08/addressing" xmlns:dnic="http://ws.dnic.gub.uy/">\
                <soap:Header>\
                <wsa:Action>%s</wsa:Action>\
                <wsa:To>%s</wsa:To>\
                <wsa:MessageID>urn:uuid:%s</wsa:MessageID>\
                </soap:Header>\
                <soap:Body>\
                <dnic:obtPersonaPorDoc><nroDocumento>%s</nroDocumento></dnic:obtPersonaPorDoc>\
                </soap:Body></soap:Envelope>""".formatted(ACTION, escape(to), UUID.randomUUID(), escape(nationalId));
    }

    static PdiLookup parse(String xml) {
        Document document = document(xml);
        String code = text(document, "codError");
        if ("1".equals(code) || "2".equals(code)) {
            return new PdiLookup.NotFound();
        }
        String birth = text(document, "fechaNacimiento");
        if (birth == null || birth.isBlank()) {
            throw new PdiUnavailableException("la PDI no devolvió la fecha de nacimiento");
        }
        String given = join(text(document, "nombre1"), text(document, "nombre2"));
        String surnames = join(text(document, "apellido1"), text(document, "apellido2"));
        return new PdiLookup.Found(
                text(document, "nroDocumento"),
                given,
                surnames,
                LocalDate.parse(birth),
                text(document, "sexo"),
                text(document, "nacionalidad"),
                text(document, "lugarNacimiento"));
    }

    private static Document document(String xml) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            return factory.newDocumentBuilder()
                    .parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new PdiUnavailableException("la respuesta de la PDI no es SOAP", e);
        }
    }

    private static String text(Document document, String localName) {
        NodeList nodes = document.getElementsByTagNameNS("*", localName);
        if (nodes.getLength() == 0) {
            nodes = document.getElementsByTagName(localName);
        }
        if (nodes.getLength() == 0) {
            return null;
        }
        Node node = nodes.item(0);
        String value = node.getTextContent();
        return value == null ? null : value.trim();
    }

    private static String join(String first, String second) {
        String left = first == null ? "" : first;
        String right = second == null ? "" : second;
        return (left + " " + right).trim();
    }

    private static String escape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
