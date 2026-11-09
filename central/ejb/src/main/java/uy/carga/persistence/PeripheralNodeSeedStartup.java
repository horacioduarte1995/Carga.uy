package uy.carga.persistence;

import jakarta.annotation.PostConstruct;
import jakarta.ejb.EJB;
import jakarta.ejb.Singleton;
import jakarta.ejb.Startup;

@Singleton
@Startup
public class PeripheralNodeSeedStartup {

    @EJB
    private PeripheralNodeSeedBean seed;

    @PostConstruct
    public void init() {
        seed.load();
    }
}
