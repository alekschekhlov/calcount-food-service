package org.calcount.food.idempotency;

import org.springframework.http.ResponseEntity;

/** Status and body of a response that is stored under an Idempotency-Key and replayed on a repeat. */
public record IdempotentResponse<T>(int status, T body) {

    public ResponseEntity<T> toResponseEntity() {
        return ResponseEntity.status(status).body(body);
    }
}
