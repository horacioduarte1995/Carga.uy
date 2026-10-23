package uy.carga.business.exception;

public class TripSyncException extends Exception {

    private static final long serialVersionUID = 1L;

    private final int status;

    public TripSyncException(int status, String message) {
        super(message);
        this.status = status;
    }

    public int getStatus() {
        return status;
    }
}
