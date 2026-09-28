package uy.carga.config;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Disposes;
import jakarta.enterprise.inject.Produces;
import jakarta.json.bind.Jsonb;
import jakarta.json.bind.JsonbBuilder;

import java.util.logging.Logger;

@ApplicationScoped
public class GeneralConfig {

    private static final Logger LOG = Logger.getLogger(GeneralConfig.class.getName());

    @ApplicationScoped
    @Produces
    public Jsonb create () {
        return JsonbBuilder.create();
    }

    public void close(@Disposes Jsonb jsonb) {
        try {
            jsonb.close();
        } catch (Exception e) {
            LOG.warning(e.getMessage());
        }
    }
}
