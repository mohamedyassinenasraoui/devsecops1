package com.devsecops.securenotes;

import java.util.UUID;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.micrometer.metrics.test.autoconfigure.AutoConfigureMetrics;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.*;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMetrics
@AutoConfigureMockMvc
class SecureNotesTest {
    private static final String PASSWORD = UUID.randomUUID().toString();
    private static final String NOTES = "/api/notes";
    private static final String JSON = "application/json";
    private static final String DRAFT = "{\"title\":\"Release rehearsal\",\"content\":\"Synthetic note\"}";
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;

    @DynamicPropertySource
    static void credentials(DynamicPropertyRegistry registry) {
        registry.add("NOTES_USER", () -> "tester");
        registry.add("NOTES_PASSWORD", () -> PASSWORD);
    }

    @Test void startupAndHealth() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components").doesNotExist());
        mvc.perform(get("/index.html")).andExpect(status().isOk())
                .andExpect(header().exists("Content-Security-Policy"));
    }

    @Test void accessControls() throws Exception {
        mvc.perform(get(NOTES)).andExpect(status().isUnauthorized());
        mvc.perform(get(NOTES).with(httpBasic("tester", "invalid"))).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/prometheus")).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/prometheus").with(httpBasic("tester", PASSWORD))).andExpect(status().isOk());
        mvc.perform(get("/actuator/env").with(httpBasic("tester", PASSWORD))).andExpect(status().isForbidden());
        mvc.perform(post(NOTES).with(httpBasic("tester", PASSWORD)).contentType(JSON).content(DRAFT))
                .andExpect(status().isForbidden());
    }

    @Test void noteLifecycleWithSessionToken() throws Exception {
        var auth = httpBasic("tester", PASSWORD);
        var grant = mvc.perform(get("/api/csrf").with(auth)).andExpect(status().isOk()).andReturn();
        var session = (MockHttpSession) grant.getRequest().getSession(false);
        assertNotNull(session);
        var token = mapper.readTree(grant.getResponse().getContentAsString());
        var header = token.get("headerName").stringValue();
        var value = token.get("token").stringValue();
        var created = mvc.perform(post(NOTES).with(auth).session(session).header(header, value)
                        .contentType(JSON).content(DRAFT)).andExpect(status().isCreated()).andReturn();
        var note = mapper.readTree(created.getResponse().getContentAsString());
        var uri = NOTES + "/" + note.get("id").stringValue();
        org.junit.jupiter.api.Assertions.assertEquals(uri, created.getResponse().getHeader("Location"));
        mvc.perform(get(uri).with(auth)).andExpect(status().isOk()).andExpect(jsonPath("$.content").value("Synthetic note"));
        mvc.perform(get(NOTES).with(auth)).andExpect(jsonPath("$[*].id",
                org.hamcrest.Matchers.hasItem(note.get("id").stringValue())));
        mvc.perform(put(uri).with(auth).session(session).header(header, value).contentType(JSON)
                        .content("{\"title\":\"Reviewed\",\"content\":\"Edited\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Reviewed"))
                .andExpect(jsonPath("$.createdAt").value(note.get("createdAt").stringValue()));
        mvc.perform(delete(uri).with(auth).session(session).header(header, value)).andExpect(status().isNoContent());
        mvc.perform(get(uri).with(auth)).andExpect(status().isNotFound());
    }

    @Test void rejectsInvalidRequests() throws Exception {
        for (String body : new String[]{"{}", "{", "{\"title\":\" \",\"content\":\"x\"}",
                "{\"title\":\"x\",\"content\":\"" + "x".repeat(4097) + "\"}"}) {
            mvc.perform(post(NOTES).with(httpBasic("tester", PASSWORD)).with(csrf())
                    .contentType(JSON).content(body)).andExpect(status().isBadRequest());
        }
        mvc.perform(get(NOTES + "/invalid").with(httpBasic("tester", PASSWORD))).andExpect(status().isBadRequest());
    }
}
