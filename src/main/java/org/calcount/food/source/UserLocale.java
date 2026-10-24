package org.calcount.food.source;

/** Country (ISO 3166-1 alpha-2, may be null) and language (ru, es, en) of the user asking. */
public record UserLocale(String country, String language) {}
