package com.route.lms.course;

import com.route.lms.common.config.JwtProperties;
import com.route.lms.common.config.SecurityConfig;
import com.route.lms.common.security.AuthenticatedUser;
import com.route.lms.common.security.SecurityErrorHandler;
import com.route.lms.course.controller.CourseController;
import com.route.lms.course.service.CourseService;
import com.route.lms.user.entity.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.Instant;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Only the web layer: the real security rules and error handler, with a mocked service and no database. */
@WebMvcTest(CourseController.class)
@EnableConfigurationProperties(JwtProperties.class)
@Import({SecurityConfig.class, SecurityErrorHandler.class})
class CourseControllerTests {

    private static final String VALID = """
            {"title":"Java","description":"The language","level":"BEGINNER"}""";

    @MockitoBean CourseService courseService;
    @Autowired MockMvc mvc;
    @Autowired JwtEncoder jwtEncoder;

    @Test
    void invalidInputIs400WithTheFields() throws Exception {
        create(Role.INSTRUCTOR, "{\"title\":\"J\",\"description\":\" \"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.message").exists())
                .andExpect(jsonPath("$.path").value("/api/v1/courses"))
                .andExpect(jsonPath("$.fieldErrors[*].field")
                        .value(containsInAnyOrder("title", "description", "level")));
        verifyNoInteractions(courseService);
    }

    @Test
    void noTokenIs401() throws Exception {
        create(null, VALID).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.fieldErrors").doesNotExist());
        verifyNoInteractions(courseService);
    }

    @Test
    void aStudentIs403() throws Exception {
        create(Role.STUDENT, VALID).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
        verifyNoInteractions(courseService);
    }

    @Test
    void anInstructorCreatesACourse() throws Exception {
        create(Role.INSTRUCTOR, VALID).andExpect(status().isCreated());
        verify(courseService).create(any(), eq(new AuthenticatedUser(7L, Role.INSTRUCTOR)));
    }

    @Test
    void anUnexpectedErrorIs500WithoutItsDetails() throws Exception {
        when(courseService.details(any(), any())).thenThrow(new IllegalStateException("secret detail"));
        mvc.perform(authorized(get("/api/v1/courses/1"), Role.STUDENT)).andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(content().string(not(containsString("secret detail"))))
                .andExpect(content().string(not(containsString("Exception"))));
    }

    private ResultActions create(Role role, String json) throws Exception {
        return mvc.perform(authorized(post("/api/v1/courses"), role)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private MockHttpServletRequestBuilder authorized(MockHttpServletRequestBuilder request, Role role) {
        if (role == null) {
            return request;
        }
        JwtClaimsSet claims = JwtClaimsSet.builder().subject("7").claim("role", role.name())
                .expiresAt(Instant.now().plusSeconds(60)).build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        return request.header("Authorization", "Bearer " + token);
    }
}
