package uz.mylive.planner.shared.error;

import java.util.Collections;
import java.util.Map;

/**
 * Domain/application exception mapped to RFC 9457 Problem Details.
 */
public class ApiException extends RuntimeException {

    private final ErrorCode errorCode;
    private final Map<String, Object> properties;

    public ApiException(ErrorCode errorCode, String detail) {
        this(errorCode, detail, Collections.emptyMap());
    }

    public ApiException(ErrorCode errorCode, String detail, Map<String, Object> properties) {
        super(detail);
        this.errorCode = errorCode;
        this.properties = properties == null ? Collections.emptyMap() : Map.copyOf(properties);
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }

    public Map<String, Object> getProperties() {
        return properties;
    }
}
