package com.acme.platform.web;

import java.net.URI;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

public class AcmeProblemFactory {

    private static final URI INVALID_REQUEST_TYPE = URI.create("https://acme.example/problems/invalid-request");

    public ProblemDetail createInvalidRequest(String code) {
        var problem = ProblemDetail.forStatus(HttpStatus.BAD_REQUEST);
        problem.setType(INVALID_REQUEST_TYPE);
        problem.setTitle("Invalid request");
        problem.setProperty("code", code);
        return problem;
    }
}
