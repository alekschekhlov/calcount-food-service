package org.calcount.food.idempotency;

import org.springframework.http.ResponseEntity;

/**
 * Status and body of a response that is stored under an Idempotency-Key and replayed on a repeat.
 *
 * @param status HTTP status code
 * @param body response body, JSON-serializable; may be null
 */
public record IdempotentResponse<T>(int status, T body) {

    /** The same status and body as an HTTP response. */
    public ResponseEntity<T> toResponseEntity() {
        return ResponseEntity.status(status).body(body);
    }
}
