package uy.carga.persistence;

import jakarta.ejb.Local;
import uy.carga.domain.Defense;

@Local
public interface DefenseDaoLocal {

    Defense save(Defense defense);

    Defense findByCase(Long caseId);
}
