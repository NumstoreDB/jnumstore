package com.numstore;

/** Thrown when numstore rejects a query or an operation fails. The message comes from numstore. */
public class NumstoreException extends RuntimeException {
    public NumstoreException(String message) {
        super(message);
    }
}
