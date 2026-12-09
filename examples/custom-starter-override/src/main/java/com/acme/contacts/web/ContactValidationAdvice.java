package com.acme.contacts.web;

import com.acme.platform.web.AcmeProblemFactory;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(assignableTypes = ContactValidationController.class)
public class ContactValidationAdvice {

    private final AcmeProblemFactory acmeProblemFactory;

    public ContactValidationAdvice(AcmeProblemFactory acmeProblemFactory) {
        this.acmeProblemFactory = acmeProblemFactory;
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleInvalidContact() {
        return acmeProblemFactory.createInvalidRequest("CONTACT_VALIDATION_FAILED");
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail handleUnreadableBody() {
        return acmeProblemFactory.createInvalidRequest("REQUEST_BODY_UNREADABLE");
    }
}
