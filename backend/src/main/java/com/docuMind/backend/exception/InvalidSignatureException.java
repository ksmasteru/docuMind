package com.docuMind.backend.exception;

// a signature that isn't a PNG image, or is too large (400)
public class InvalidSignatureException extends RuntimeException {
    public InvalidSignatureException(String message)
    {
        super(message);
    }
}
