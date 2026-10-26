package org.calcount.food.web;

/**
 * A request value that bean validation cannot judge (unknown time zone, range too long, ...) is
 * invalid: 400.
 */
public class InvalidRequestException extends RuntimeException {

    public InvalidRequestException(String message) {
        super(message);
    }
}
