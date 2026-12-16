
package com.app.listings.messaging.exception;

/**
 * Indicates that the message broker is unavailable.
 */
public class BrokerUnavailableException extends RuntimeException {

    public BrokerUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
