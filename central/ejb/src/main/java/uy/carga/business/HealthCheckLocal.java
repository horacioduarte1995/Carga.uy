package uy.carga.business;

import jakarta.ejb.Local;

/** La base responde. Lo usa el health del central. */
@Local
public interface HealthCheckLocal {

    boolean databaseUp();
}
