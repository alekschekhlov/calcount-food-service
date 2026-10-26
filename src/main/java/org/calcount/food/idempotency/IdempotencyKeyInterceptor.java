package org.calcount.food.idempotency;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Set;
import org.springframework.web.servlet.HandlerInterceptor;

/** Every POST and PATCH must carry an Idempotency-Key: one rule for all writes, checked in one place. */
public class IdempotencyKeyInterceptor implements HandlerInterceptor {

    /** Name of the request header. */
    public static final String HEADER = "Idempotency-Key";
    static final int MAX_LENGTH = 255;

    private static final Set<String> METHODS = Set.of("POST", "PATCH");

    /**
     * Rejects a POST or PATCH without a usable key; other methods (GET, PUT, DELETE are idempotent
     * by method) pass. Only presence and length are checked here; replay happens in {@link IdempotentExecutor}.
     *
     * @throws InvalidIdempotencyKeyException (400) if the header is missing, blank or over {@value #MAX_LENGTH} characters
     */
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (METHODS.contains(request.getMethod())) {
            String key = request.getHeader(HEADER);
            if (key == null || key.isBlank()) {
                throw new InvalidIdempotencyKeyException("The " + HEADER + " header is required for POST and PATCH");
            }
            if (key.length() > MAX_LENGTH) {
                throw new InvalidIdempotencyKeyException(
                        "The " + HEADER + " header is longer than " + MAX_LENGTH + " characters");
            }
        }
        return true;
    }
}
