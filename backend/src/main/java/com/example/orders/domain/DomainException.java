package com.example.orders.domain;

/** Business rule violation. Unchecked: callers (e.g. the web layer) map it to an HTTP error. */
public class DomainException extends RuntimeException {

    public DomainException(String message) {
        super(message);
    }
}
