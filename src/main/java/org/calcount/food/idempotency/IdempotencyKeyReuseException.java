package org.calcount.food.idempotency;

/** The same key arrived with a different request (another body hash for the same endpoint): 422. */
public class IdempotencyKeyReuseException extends RuntimeException {

    public IdempotencyKeyReuseException(String key, String endpoint) {
        super("Idempotency-Key '%s' was already used for %s with a different request".formatted(key, endpoint));
    }
}
