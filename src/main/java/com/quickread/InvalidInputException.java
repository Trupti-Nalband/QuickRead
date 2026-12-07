package com.quickread;

/** Thrown for user mistakes (empty text, wrong file type...). Shown as a friendly message. */
public class InvalidInputException extends RuntimeException {
    public InvalidInputException(String message) {
        super(message);
    }
}
