package org.calcount.food.web;

/** A request value that bean validation cannot judge is invalid: 400. */
public class InvalidRequestException extends RuntimeException {

    public InvalidRequestException(String message) {
        super(message);
    }
}
