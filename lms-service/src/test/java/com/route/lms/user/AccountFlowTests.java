package com.route.lms.user;

import com.route.lms.ApiTest;
import com.route.lms.user.entity.Role;
import com.route.lms.user.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import javax.imageio.ImageIO;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AccountFlowTests extends ApiTest {

    private String admin;

    @BeforeEach
    void setUp() {
        admin = token(user("Boss", Role.ADMIN));
    }

    @Test
    void anInstructorTeachesOnlyAfterApproval() throws Exception {
        post("/auth/register", null, apply("apply@api.test", "too short"), 400);
        int id = read(post("/auth/register", null, apply("apply@api.test", "I taught Java for five years."), 201),
                "$.id");
        String waiting = login("apply@api.test", PASSWORD, 200);
        assertThat(AccountFlowTests.<String>read(get("/users/me", read(waiting, "$.accessToken")), "$.status"))
                .isEqualTo("PENDING");
        String draft = "{\"title\":\"Zz Mine\",\"description\":\"d\",\"level\":\"BEGINNER\"}";
        post("/courses", read(waiting, "$.accessToken"), draft, 403);
        assertThat(get("/admin/users?status=PENDING&size=50", admin)).contains("apply@api.test");
        assertThat(get("/admin/users?q=apply@api", admin)).doesNotContain("apply@api.test");
        assertThat(get("/notifications", admin)).contains("applied to teach");

        changeStatus(id, "ACTIVE", 200);
        String fresh = post("/auth/refresh", null, "{\"refreshToken\":\"%s\"}".formatted(
                AccountFlowTests.<String>read(waiting, "$.refreshToken")), 200);
        post("/courses", read(fresh, "$.accessToken"), draft, 201);
        call(HttpMethod.DELETE, "/admin/users/" + id + "/application", admin, null, 409);
    }

    @Test
    void aDeclinedApplicantCanApplyAgain() throws Exception {
        String json = apply("again@api.test", "I taught Oracle for five years.");
        int id = read(post("/auth/register", null, json, 201), "$.id");
        login("again@api.test", PASSWORD, 200);
        call(HttpMethod.DELETE, "/admin/users/" + id + "/application", admin, null, 204);
        login("again@api.test", PASSWORD, 401);
        post("/auth/register", null, json, 201);
    }

    @Test
    void aSuspendedAccountCannotLogInOrRefresh() throws Exception {
        User student = user("Paused Person", Role.STUDENT);
        String session = login(student.getEmail(), PASSWORD, 200);
        call(HttpMethod.GET, "/admin/users", token(student), null, 403);
        changeStatus(student.getId(), "SUSPENDED", 200);
        assertThat(login(student.getEmail(), PASSWORD, 403)).contains("ACCOUNT_SUSPENDED");
        login(student.getEmail(), "Wrong-2027!", 401);
        post("/auth/refresh", null, "{\"refreshToken\":\"%s\"}".formatted(
                AccountFlowTests.<String>read(session, "$.refreshToken")), 401);
        changeStatus(student.getId(), "ACTIVE", 200);
        login(student.getEmail(), PASSWORD, 200);
        changeStatus(student.getId(), "PENDING", 409);
    }

    @Test
    void everyoneEditsTheirOwnProfile() throws Exception {
        user("Taken", Role.STUDENT);
        User student = user("Editor", Role.STUDENT);
        String token = token(student);
        String profile = "{\"fullName\":\"New Name\",\"email\":\"%s\",\"phone\":\"01012345678\",\"bio\":\"Hello\"}";
        call(HttpMethod.PUT, "/users/me", token, profile.formatted("taken@api.test"), 409);
        String saved = call(HttpMethod.PUT, "/users/me", token, profile.formatted("Editor2@api.test"), 200);
        assertThat(saved).contains("New Name", "editor2@api.test", "01012345678", "Hello");
        call(HttpMethod.PUT, "/users/me", token, profile.formatted("bad"), 400);
        for (String phone : new String[]{"+201096896712", "00201096896712", "+20 109 689 6712"}) {
            assertThat(call(HttpMethod.PUT, "/users/me", token,
                    profile.formatted("editor2@api.test").replace("01012345678", phone), 200))
                    .contains("\"phone\":\"01096896712\"");
        }
        call(HttpMethod.PUT, "/users/me", token,
                profile.formatted("editor2@api.test").replace("01012345678", "+201396896712"), 400);

        String emails = call(HttpMethod.PUT, "/users/me/emails", token,
                "{\"grades\":false,\"news\":true,\"posts\":true,\"due\":false}", 200);
        assertThat(AccountFlowTests.<Boolean>read(emails, "$.emails.grades")).isFalse();
        assertThat(AccountFlowTests.<Boolean>read(emails, "$.emails.news")).isTrue();

        call(HttpMethod.PUT, "/users/me/password", token,
                "{\"currentPassword\":\"nope\",\"newPassword\":\"Another-2027\"}", 422);
        call(HttpMethod.PUT, "/users/me/password", token,
                "{\"currentPassword\":\"%s\",\"newPassword\":\"Another-2027\"}".formatted(PASSWORD), 204);
        login("editor2@api.test", PASSWORD, 401);
        login("editor2@api.test", "Another-2027", 200);
    }

    @Test
    void aPhotoIsCroppedAndPublic() throws Exception {
        String token = token(user("Photo", Role.STUDENT));
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(40, 20, BufferedImage.TYPE_INT_RGB), "png", png);
        String body = mvc.perform(photo(png.toByteArray(), token)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        byte[] saved = mvc.perform(request(HttpMethod.GET, URI.create(AccountFlowTests.read(body, "$.photoUrl"))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(saved));
        assertThat(image.getWidth()).isEqualTo(256);
        assertThat(image.getHeight()).isEqualTo(256);
        mvc.perform(photo("not an image".getBytes(StandardCharsets.UTF_8), token))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void aResetLinkWorksOnce() throws Exception {
        User student = user("Forgetful", Role.STUDENT);
        post("/auth/forgot-password", null, "{\"email\":\"nobody@api.test\"}", 204);
        post("/auth/forgot-password", null, "{\"email\":\"forgetful@api.test\"}", 204);
        assertThat(em.createQuery("select count(r) from PasswordReset r where r.user.id = :id", Long.class)
                .setParameter("id", student.getId()).getSingleResult()).isEqualTo(1);
        String link = "known-token";
        em.createQuery("update PasswordReset r set r.token = :token where r.user.id = :id")
                .setParameter("token", sha256(link)).setParameter("id", student.getId()).executeUpdate();
        String json = "{\"token\":\"%s\",\"password\":\"Fresh-2027\"}".formatted(link);
        post("/auth/reset-password", null, json.replace(link, "wrong"), 422);
        post("/auth/reset-password", null, json, 204);
        post("/auth/reset-password", null, json, 422);
        login("forgetful@api.test", "Fresh-2027", 200);
    }

    private static String sha256(String text) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(text.getBytes(StandardCharsets.UTF_8)));
    }

    private static MockMultipartHttpServletRequestBuilder photo(byte[] content, String token) {
        return multipart(HttpMethod.PUT, "/api/v1/users/me/photo")
                .file(new MockMultipartFile("file", "me.png", "image/png", content))
                .header("Authorization", "Bearer " + token);
    }

    private void changeStatus(Number id, String next, int expected) throws Exception {
        call(HttpMethod.PATCH, "/admin/users/" + id + "/status", admin, "{\"status\":\"" + next + "\"}", expected);
    }

    private String login(String email, String password, int status) throws Exception {
        return post("/auth/login", null, "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password), status);
    }

    private static String apply(String email, String bio) {
        return ("{\"fullName\":\"Zz Applicant\",\"email\":\"%s\",\"password\":\"%s\",\"teacher\":true,"
                + "\"bio\":\"%s\"}").formatted(email, PASSWORD, bio);
    }
}
