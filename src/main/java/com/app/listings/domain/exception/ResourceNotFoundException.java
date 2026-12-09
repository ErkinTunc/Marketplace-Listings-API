package com.app.listings.domain.exception;

/**
 * Thrown when a listing cannot be found.
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
