package org.calcount.food.source;

/** A source could not answer (timeout, 5xx, rate limit, open circuit). Not the same as "not found". */
public class SourceUnavailableException extends RuntimeException {

    public SourceUnavailableException(String source, String reason, Throwable cause) {
        super("Source '%s' unavailable: %s".formatted(source, reason), cause);
    }
}
