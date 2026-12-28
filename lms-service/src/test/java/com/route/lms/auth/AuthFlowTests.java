package com.route.lms.auth;

import com.jayway.jsonpath.JsonPath;
import com.route.lms.auth.service.TokenService;
import com.route.lms.user.entity.RefreshToken;
import com.route.lms.user.entity.Role;
import com.route.lms.user.entity.User;
import com.route.lms.user.repository.RefreshTokenRepository;
import com.route.lms.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AuthFlowTests {

    private static final String EMAIL = "auth-test@example.test";
    private static final String PASSWORD = "secret123";

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired RefreshTokenRepository refreshTokens;
    @Autowired TokenService tokens;
    @Autowired JwtEncoder jwtEncoder;

    @Test
    void registerAlwaysCreatesStudentAndHidesPassword() throws Exception {
        send("/api/v1/auth/register", """
                {"fullName":"Sara Ali","email":"Auth-Test@example.test","password":"secret123",
                 "phone":"01012345678","role":"ADMIN"}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(EMAIL))
                .andExpect(jsonPath("$.role").value("STUDENT"))
                .andExpect(jsonPath("$.password").doesNotExist());
        assertThat(users.findByEmail(EMAIL).orElseThrow().getPassword()).startsWith("$2");
    }

    @Test
    void registerRejectsInvalidFields() throws Exception {
        send("/api/v1/auth/register", """
                {"fullName":"  a  ","email":"nope","password":"onlyletters","phone":"01312345678"}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.path").value("/api/v1/auth/register"))
                .andExpect(jsonPath("$.fieldErrors[*].field")
                        .value(containsInAnyOrder("fullName", "email", "password", "phone")));
    }

    @Test
    void registerRejectsPasswordTooLongForBcrypt() throws Exception {
        register(EMAIL, "ع1".repeat(30)).andExpect(status().isBadRequest());
    }

    @Test
    void registerRejectsExistingEmail() throws Exception {
        register(EMAIL, PASSWORD).andExpect(status().isCreated());
        register(EMAIL.toUpperCase(), PASSWORD).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_ALREADY_EXISTS"));
    }

    @Test
    void malformedJsonIs400() throws Exception {
        send("/api/v1/auth/login", "{").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }

    @Test
    void wrongEmailAndWrongPasswordGetTheSameAnswer() throws Exception {
        register(EMAIL, PASSWORD);
        String wrongPassword = login(EMAIL, "wrong1234").andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();
        String wrongEmail = login("nobody@example.test", PASSWORD).andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();
        assertThat(JsonPath.<String>read(wrongPassword, "$.message")).isEqualTo(JsonPath.read(wrongEmail, "$.message"));
        assertThat(JsonPath.<String>read(wrongPassword, "$.code")).isEqualTo(JsonPath.read(wrongEmail, "$.code"));
        login(EMAIL, "x".repeat(100)).andExpect(status().isUnauthorized());
    }

    @Test
    void loginThenProfileThenRefreshThenLogout() throws Exception {
        register(EMAIL, PASSWORD);
        String body = login(EMAIL, PASSWORD).andExpect(status().isOk())
                .andExpect(jsonPath("$.expiresIn").value(900))
                .andReturn().getResponse().getContentAsString();
        String access = JsonPath.read(body, "$.accessToken");
        String refresh = JsonPath.read(body, "$.refreshToken");

        me(access).andExpect(status().isOk()).andExpect(jsonPath("$.email").value(EMAIL))
                .andExpect(jsonPath("$.password").doesNotExist());
        assertThat(refreshTokens.findByToken(refresh)).as("the raw token is never stored").isEmpty();

        String renewed = JsonPath.read(refresh(refresh).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.accessToken");
        me(renewed).andExpect(status().isOk());

        mvc.perform(post("/api/v1/auth/logout").header("Authorization", "Bearer " + access))
                .andExpect(status().isNoContent());
        refresh(refresh).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));
    }

    @Test
    void expiredAndUnknownRefreshTokensAre401() throws Exception {
        String raw = tokens.issueRefreshToken(user(Role.STUDENT));
        refresh(raw).andExpect(status().isOk());
        RefreshToken saved = refreshTokens.findAll().stream()
                .max(java.util.Comparator.comparing(RefreshToken::getId)).orElseThrow();
        saved.setExpiresAt(LocalDateTime.now().minusSeconds(1));
        refreshTokens.saveAndFlush(saved);
        refresh(raw).andExpect(status().isUnauthorized());
        refresh("unknown").andExpect(status().isUnauthorized());
    }

    @Test
    void missingTamperedAndExpiredAccessTokensAre401() throws Exception {
        mvc.perform(get("/api/v1/users/me")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        User user = user(Role.STUDENT);
        String[] parts = tokens.issueAccessToken(user).split("\\.");
        me(parts[0] + "." + parts[1] + "." + "A".repeat(43)).andExpect(status().isUnauthorized());

        JwtClaimsSet expired = JwtClaimsSet.builder().subject(user.getId().toString()).claim("role", "STUDENT")
                .issuedAt(Instant.now().minusSeconds(1000)).expiresAt(Instant.now().minusSeconds(100)).build();
        me(jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), expired))
                .getTokenValue()).andExpect(status().isUnauthorized());
    }

    @Test
    void onlyAdminCreatesInstructors() throws Exception {
        String json = """
                {"fullName":"New Teacher","email":"new-teacher@example.test","password":"secret123"}""";
        String student = tokens.issueAccessToken(user(Role.STUDENT));
        mvc.perform(post("/api/v1/admin/users").header("Authorization", "Bearer " + student)
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
        send("/api/v1/admin/users", json).andExpect(status().isUnauthorized());

        String admin = tokens.issueAccessToken(user(Role.ADMIN));
        mvc.perform(post("/api/v1/admin/users").header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.role").value("INSTRUCTOR"));
    }

    @Test
    void unknownRouteAndWrongMethodKeepTheErrorShape() throws Exception {
        String token = tokens.issueAccessToken(user(Role.STUDENT));
        mvc.perform(get("/api/v1/nothing").header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(get("/api/v1/auth/login").header("Authorization", "Bearer " + token))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    void corsAllowsOnlyTheConfiguredOrigin() throws Exception {
        mvc.perform(options("/api/v1/auth/login").header("Origin", "http://localhost:3000")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:3000"));
        mvc.perform(options("/api/v1/auth/login").header("Origin", "http://evil.test")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden());
    }

    private User user(Role role) {
        return users.saveAndFlush(User.builder().fullName("Auth Test").email(role + "-auth@example.test")
                .password("unused").role(role).build());
    }

    private ResultActions register(String email, String password) throws Exception {
        return send("/api/v1/auth/register",
                "{\"fullName\":\"Sara Ali\",\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password));
    }

    private ResultActions login(String email, String password) throws Exception {
        return send("/api/v1/auth/login", "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password));
    }

    private ResultActions refresh(String token) throws Exception {
        return send("/api/v1/auth/refresh", "{\"refreshToken\":\"%s\"}".formatted(token));
    }

    private ResultActions me(String token) throws Exception {
        return mvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer " + token));
    }

    private ResultActions send(String path, String json) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json));
    }
}
