package host.muspelheim.imageapi.error;

import org.springframework.http.HttpStatus;

/** A failure we can turn into a clean HTTP status + JSON message. */
public class ApiException extends RuntimeException {

    private final HttpStatus status;

    public ApiException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus status() {
        return status;
    }

    public static ApiException badRequest(String m)      { return new ApiException(HttpStatus.BAD_REQUEST, m); }
    public static ApiException forbidden(String m)       { return new ApiException(HttpStatus.FORBIDDEN, m); }
    public static ApiException payloadTooLarge(String m)  { return new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, m); }
    public static ApiException serviceBusy(String m)      { return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, m); }
    public static ApiException badGateway(String m)       { return new ApiException(HttpStatus.BAD_GATEWAY, m); }
}
