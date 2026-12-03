package com.docuMind.backend.exception;

// a client number, pump code or part reference that is already taken (409)
public class DuplicateRecordException extends RuntimeException {
    public DuplicateRecordException(String message)
    {
        super(message);
    }
}
