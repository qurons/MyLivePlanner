package uz.mylive.planner.shared.error;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Translates domain and validation errors into RFC 9457 Problem Details responses.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final String ERROR_BASE_URI = "https://api.myliveplanner.uz/errors/";

    @ExceptionHandler(ApiException.class)
    public ProblemDetail handleApiException(ApiException ex, HttpServletRequest request) {
        ErrorCode code = ex.getErrorCode();
        String locale = request.getHeader(HttpHeaders.ACCEPT_LANGUAGE);
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(code.status(), ex.getMessage());
        problem.setType(URI.create(ERROR_BASE_URI + code.code().toLowerCase().replace('_', '-')));
        problem.setTitle(code.localizedTitle(locale));
        problem.setProperty("code", code.code());
        ex.getProperties().forEach(problem::setProperty);
        return problem;
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(MethodArgumentNotValidException ex, HttpServletRequest request) {
        String locale = request.getHeader(HttpHeaders.ACCEPT_LANGUAGE);
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            fieldErrors.put(error.getField(), error.getDefaultMessage());
        }
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, "Soʻrov maydonlarida xatolik mavjud");
        problem.setType(URI.create(ERROR_BASE_URI + "validation-error"));
        problem.setTitle(ErrorCode.VALIDATION_ERROR.localizedTitle(locale));
        problem.setProperty("code", ErrorCode.VALIDATION_ERROR.code());
        problem.setProperty("errors", fieldErrors);
        return problem;
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail handleAccessDenied(AccessDeniedException ex, HttpServletRequest request) {
        String locale = request.getHeader(HttpHeaders.ACCEPT_LANGUAGE);
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, "Ruxsat yetarli emas");
        problem.setType(URI.create(ERROR_BASE_URI + "forbidden"));
        problem.setTitle(ErrorCode.FORBIDDEN.localizedTitle(locale));
        problem.setProperty("code", ErrorCode.FORBIDDEN.code());
        return problem;
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail handleIllegalArgument(IllegalArgumentException ex, HttpServletRequest request) {
        String locale = request.getHeader(HttpHeaders.ACCEPT_LANGUAGE);
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        problem.setType(URI.create(ERROR_BASE_URI + "validation-error"));
        problem.setTitle(ErrorCode.VALIDATION_ERROR.localizedTitle(locale));
        problem.setProperty("code", ErrorCode.VALIDATION_ERROR.code());
        return problem;
    }
}
