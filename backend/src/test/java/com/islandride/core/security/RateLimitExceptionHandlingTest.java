package com.islandride.core.security;

import com.islandride.core.exception.RateLimitExceededException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(RateLimitExceptionHandlingTest.TestRateLimitController.class)
class RateLimitExceptionHandlingTest {

    @Autowired
    private MockMvc mockMvc;

    @TestConfiguration
    @RestController
    static class TestRateLimitController {
        @GetMapping("/api/v1/test/rate-limited-endpoint")
        public String triggerRateLimit() {
            throw new RateLimitExceededException("Rate limit exceeded. Please try again shortly.", 75L);
        }
    }

    @Test
    @DisplayName("RateLimitExceededException is translated to HTTP 429 with standard ErrorResponse and Retry-After header")
    void rateLimitExceptionReturns429WithRetryAfterHeader() throws Exception {
        mockMvc.perform(get("/api/v1/test/rate-limited-endpoint")
                        .with(user("test_tourist").roles("TOURIST"))
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string(HttpHeaders.RETRY_AFTER, "75"))
                .andExpect(jsonPath("$.type").value("https://errors.islandride.in/rate-limit-exceeded"))
                .andExpect(jsonPath("$.title").value("Too Many Requests"))
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.detail").value("Rate limit exceeded. Please try again shortly."))
                .andExpect(jsonPath("$.instance").value("/api/v1/test/rate-limited-endpoint"))
                .andExpect(jsonPath("$.correlationId").isNotEmpty());
    }
}

