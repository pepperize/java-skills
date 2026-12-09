package com.acme.platform.web;

import org.springframework.http.ProblemDetail;

public class AcmeProblemFactoryV2 {

    private final AcmeProblemFactory responseFactory;

    public AcmeProblemFactoryV2(AcmeProblemFactory responseFactory) {
        this.responseFactory = responseFactory;
    }

    public ProblemDetail createInvalidRequest(String code) {
        // The example preserves the wire shape while modeling a separate rollout entry point.
        return responseFactory.createInvalidRequest(code);
    }
}
