package com.velo.payment.infrastructure.config;

import lombok.Data;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Optional;

@Component
public class JwtUtil {

    private static final Logger log = LoggerFactory.getLogger(JwtUtil.class);

    private final RestTemplate restTemplate;
    private final String authVerifyUrl;

    public JwtUtil(@Value("${auth.verify-url:http://identity-driver:8000/api/v1/auth/verify}") String authVerifyUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3000);
        factory.setReadTimeout(3000);
        this.restTemplate = new RestTemplate(factory);
        this.authVerifyUrl = authVerifyUrl;
    }

    public Optional<VerifiedUser> verifyWithIam(String token) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setBearerAuth(token);
            HttpEntity<Void> entity = new HttpEntity<>(headers);

            ResponseEntity<VerifyResponse> response = restTemplate.exchange(
                    authVerifyUrl,
                    HttpMethod.GET,
                    entity,
                    VerifyResponse.class
            );

            VerifyResponse body = response.getBody();
            if (response.getStatusCode().is2xxSuccessful() && body != null && body.isValid() && body.getUser_id() != null) {
                List<String> roles = (body.getRoles() != null && !body.getRoles().isEmpty())
                        ? body.getRoles()
                        : (body.getRole() != null ? List.of(body.getRole()) : List.of());
                return Optional.of(new VerifiedUser(body.getUser_id(), roles, body.getEmail()));
            }
            return Optional.empty();
        } catch (Exception ex) {
            log.warn("IAM synchronous token verification failed: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    @Data
    public static class VerifyResponse {
        private boolean valid;
        private String user_id;
        private String role;
        private List<String> roles;
        private String email;
    }

    public record VerifiedUser(String userId, List<String> roles, String email) {}
}
