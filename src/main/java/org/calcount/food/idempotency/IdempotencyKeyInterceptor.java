package org.calcount.food.idempotency;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Set;
import org.springframework.web.servlet.HandlerInterceptor;

/** Every POST and PATCH must carry an Idempotency-Key: one rule for all writes, checked in one place. */
public class IdempotencyKeyInterceptor implements HandlerInterceptor {

    public static final String HEADER = "Idempotency-Key";
    static final int MAX_LENGTH = 255;

    private static final Set<String> METHODS = Set.of("POST", "PATCH");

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
