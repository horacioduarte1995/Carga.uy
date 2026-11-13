package uy.carga.business.dto;

import jakarta.json.bind.annotation.JsonbProperty;

public class UnreadNotifications {

    private final long unread;

    public UnreadNotifications(long unread) {
        this.unread = unread;
    }

    @JsonbProperty("noLeidas")
    public long getUnread() {
        return unread;
    }
}
