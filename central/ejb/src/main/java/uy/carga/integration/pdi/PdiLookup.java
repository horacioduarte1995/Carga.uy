package uy.carga.integration.pdi;

import java.time.LocalDate;

/**
 * Resultado de consultar la DNIC. Unavailable no corta el login: los datos se completan después.
 */
public sealed interface PdiLookup {

    record Found(String nationalId, String givenNames, String surnames, LocalDate birthDate, String sex,
                 String nationality, String birthPlace) implements PdiLookup {

        public String fullName() {
            String name = ((givenNames == null ? "" : givenNames) + " " + (surnames == null ? "" : surnames)).trim();
            return name.isEmpty() ? null : name;
        }

        public boolean ofAge(LocalDate today) {
            return birthDate != null && !birthDate.plusYears(18).isAfter(today);
        }
    }

    record NotFound() implements PdiLookup {
    }

    record Unavailable(String reason) implements PdiLookup {
    }
}
