package uy.carga.pdi;

import org.apache.cxf.jaxws.JaxWsServerFactoryBean;

import java.util.logging.Logger;

/** Publica el servicio de la DNIC. El WSDL queda en {@code /dnic?wsdl}. */
public final class PdiServer {

    private static final Logger LOG = Logger.getLogger(PdiServer.class.getName());

    private PdiServer() {
    }

    public static void main(String[] args) throws InterruptedException {
        String port = System.getenv().getOrDefault("PORT", "8080");
        String address = "http://0.0.0.0:" + port + "/dnic";
        JaxWsServerFactoryBean factory = new JaxWsServerFactoryBean();
        factory.setServiceClass(DnicService.class);
        factory.setServiceBean(new DnicService());
        factory.setAddress(address);
        factory.create();
        LOG.info("PDI escuchando en " + address + " (WSDL " + address + "?wsdl)");
        Thread.currentThread().join();
    }
}
