package org.calcount.food.user;

/** Defaults for a user that does not exist yet; ignored when the identity is already known. */
public record IdentityRequest(String timezone, String language) {}
