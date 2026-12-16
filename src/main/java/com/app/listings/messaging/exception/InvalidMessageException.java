
package com.app.listings.messaging.exception;

import java.util.Map;

/**
 * Thrown when a message violates a conversation business rule.
 */
public class InvalidMessageException extends RuntimeException {

    //--------------------- Attributes -----------------

    private final Map<String, String> fields;

    //--------------------- Constructor -----------------

    /**
     * Creates a validation exception associated with a specific field.
     *
     * @param field the field responsible for the validation failure
     * @param message the explanation of the violated business rule
     */
    public InvalidMessageException(String field, String message) {
        super(message);
        this.fields = Map.of(field, message);
    }

    //--------------------- Getters -----------------

    public Map<String, String> getFields() {
        return fields;
    }
}
