package nasapower;

/** Power errors */
public class PowerApiException extends RuntimeException {
    private static final long serialVersionUID = 1L;
    private final int statusCode;

    public PowerApiException(String message) {
        this(message, -1, null);
    }

    public PowerApiException(String message, int statusCode) {
        this(message, statusCode, null);
    }

    public PowerApiException(String message, int statusCode, Throwable cause) {
        super(message, cause);
        this.statusCode = statusCode;
    }

    /** HTTP status code for the request. Returns -1 if the failiure wasnt a HTTP issue */
    public int statusCode() {
        return statusCode;
    }
}
