package com.acme.contacts.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ContactValidationController {

    @PostMapping(path = "/api/{audience}/contacts/validation", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void validateContact(@Valid @RequestBody ContactRequest contact) {
        // Spring MVC has already bound and validated the contact.
    }

    public record ContactRequest(@NotBlank String displayName) {
    }
}
