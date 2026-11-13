package uy.carga.business.dto;

import jakarta.json.bind.annotation.JsonbProperty;
import java.time.Instant;
import uy.carga.domain.CompanyNotificationType;

public class CompanyNotificationView {

    private final Long id;
    private final Long caseId;
    private final CompanyNotificationType type;
    private final String message;
    private final Instant createdAt;
    private final Instant readAt;

    public CompanyNotificationView(
            Long id,
            Long caseId,
            CompanyNotificationType type,
            String message,
            Instant createdAt,
            Instant readAt) {
        this.id = id;
        this.caseId = caseId;
        this.type = type;
        this.message = message;
        this.createdAt = createdAt;
        this.readAt = readAt;
    }

    public Long getId() {
        return id;
    }

    @JsonbProperty("casoId")
    public Long getCaseId() {
        return caseId;
    }

    @JsonbProperty("tipo")
    public CompanyNotificationType getType() {
        return type;
    }

    @JsonbProperty("mensaje")
    public String getMessage() {
        return message;
    }

    @JsonbProperty("creada")
    public Instant getCreatedAt() {
        return createdAt;
    }

    @JsonbProperty("fechaLectura")
    public Instant getReadAt() {
        return readAt;
    }
}
