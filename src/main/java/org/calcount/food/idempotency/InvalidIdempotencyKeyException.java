package org.calcount.food.idempotency;

/** The Idempotency-Key header of a POST or PATCH is missing, blank or too long: 400. */
public class InvalidIdempotencyKeyException extends RuntimeException {

    public InvalidIdempotencyKeyException(String message) {
        super(message);
    }
}
