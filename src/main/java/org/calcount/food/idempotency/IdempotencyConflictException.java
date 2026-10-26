package org.calcount.food.idempotency;

/**
 * The first request with this key is still running (the duplicate waited past the lock timeout):
 * 409, the client retries.
 */
public class IdempotencyConflictException extends RuntimeException {

    public IdempotencyConflictException(String key, String endpoint, Throwable cause) {
        super("A request with Idempotency-Key '%s' for %s is still in progress".formatted(key, endpoint), cause);
    }
}
