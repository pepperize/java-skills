package com.acme.contacts.web;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ContactValidationControllerIT {

    private static final String ENDPOINT = "/api/contacts/validation";
    private static final String INVALID_REQUEST_TYPE = "https://acme.example/problems/invalid-request";

    @Autowired
    private MockMvc sut;

    @Test
    void givenValidContact_shouldReturnNoContent() throws Exception {
        sut.perform(post(ENDPOINT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"displayName":"Ada Lovelace"}
                                """))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"displayName\":\" \"}"})
    void givenInvalidContact_shouldPreservePublishedValidationError(String request) throws Exception {
        sut.perform(post(ENDPOINT).contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value(INVALID_REQUEST_TYPE))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("CONTACT_VALIDATION_FAILED"));
    }

    @Test
    void givenMalformedJson_shouldPreservePublishedUnreadableBodyError() throws Exception {
        sut.perform(post(ENDPOINT).contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value(INVALID_REQUEST_TYPE))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("REQUEST_BODY_UNREADABLE"));
    }
}
