package org.calcount.food.web;

/** A dependency (an outside food source) is down or limited right now; the caller should retry: 503. */
public class ServiceUnavailableException extends RuntimeException {

    public ServiceUnavailableException(String message) {
        super(message);
    }
}
