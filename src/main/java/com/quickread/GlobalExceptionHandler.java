package com.quickread;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.io.IOException;

/** Turns errors into a friendly page instead of Spring's default "Whitelabel Error Page". */
@ControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(InvalidInputException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public String invalidInput(InvalidInputException e, Model model) {
        model.addAttribute("message", e.getMessage());
        return "error-message";
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    @ResponseStatus(HttpStatus.PAYLOAD_TOO_LARGE)
    public String tooLarge(MaxUploadSizeExceededException e, Model model) {
        model.addAttribute("message", "That file is too large. The limit is 20 MB.");
        return "error-message";
    }

    @ExceptionHandler(IOException.class)
    @ResponseStatus(HttpStatus.UNPROCESSABLE_ENTITY)
    public String unreadable(IOException e, Model model) {
        log.warn("Could not read uploaded file", e);
        model.addAttribute("message", "We could not read that file. Is it a valid, uncorrupted PDF?");
        return "error-message";
    }

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public String generic(Exception e, Model model) {
        log.error("Unexpected error", e);
        model.addAttribute("message", "Something went wrong on our side. Please try again.");
        return "error-message";
    }
}
