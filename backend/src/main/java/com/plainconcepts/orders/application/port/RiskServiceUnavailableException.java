package com.plainconcepts.orders.application.port;

/** The risk service did not answer or answered with an error. */
public class RiskServiceUnavailableException extends RuntimeException {

    public RiskServiceUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
