package uy.carga.business.dto;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CreateWaybillRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long industryId;
    private Long cargoTypeId;
    private BigDecimal volume;
    private LocalDate tripDate;
    private String origin;
    private String destination;
}
