package com.route.lms.file;

import com.route.lms.ApiTest;
import com.route.lms.user.entity.Role;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

import java.net.URI;
import java.nio.charset.StandardCharsets;

import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class FileFlowTests extends ApiTest {

    private static final byte[] CONTENT = "0123456789".getBytes(StandardCharsets.UTF_8);

    @Test
    void onlyASignedLinkOpensAFile() throws Exception {
        String token = token(user("Uploader", Role.STUDENT));
        String body = mvc.perform(multipart("/api/v1/files")
                        .file(new MockMultipartFile("file", "C:\\docs\\notes.pdf", "application/pdf", CONTENT))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.name").value("notes.pdf"))
                .andReturn().getResponse().getContentAsString();
        em.flush();
        String url = read(body, "$.url");
        mvc.perform(request(HttpMethod.GET, URI.create(url))).andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf")).andExpect(content().bytes(CONTENT));
        mvc.perform(request(HttpMethod.GET, URI.create(url)).header("Range", "bytes=2-4"))
                .andExpect(status().isPartialContent()).andExpect(content().string("234"));
        mvc.perform(request(HttpMethod.GET, URI.create(url + "0"))).andExpect(status().isForbidden());
        mvc.perform(request(HttpMethod.GET, URI.create(url.replaceAll("expires=\\d", "expires=9"))))
                .andExpect(status().isForbidden());
        mvc.perform(request(HttpMethod.GET, URI.create("/api/v1/files/1"))).andExpect(status().isBadRequest());
    }

    @Test
    void aPageIsNeverShownInTheBrowser() throws Exception {
        String token = token(user("Html", Role.STUDENT));
        String body = mvc.perform(multipart("/api/v1/files")
                .file(new MockMultipartFile("file", "x.html", "text/html", "<script>1</script>".getBytes()))
                .header("Authorization", "Bearer " + token)).andReturn().getResponse().getContentAsString();
        em.flush();
        mvc.perform(request(HttpMethod.GET, URI.create(FileFlowTests.<String>read(body, "$.url"))))
                .andExpect(content().contentType("application/octet-stream"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Content-Disposition", startsWith("attachment")));
    }

    @Test
    void sizeAndSignInAreChecked() throws Exception {
        String student = token(user("Sizes", Role.STUDENT));
        String teacher = token(user("Sizes teacher", Role.INSTRUCTOR));
        byte[] big = new byte[20 * 1024 * 1024 + 1];
        mvc.perform(video(big, student)).andExpect(status().isContentTooLarge());
        mvc.perform(video(big, teacher)).andExpect(status().isCreated());
        mvc.perform(video(new byte[0], teacher)).andExpect(status().isUnprocessableContent());
        mvc.perform(multipart("/api/v1/files").file(new MockMultipartFile("file", CONTENT)))
                .andExpect(status().isUnauthorized());
    }

    private static MockMultipartHttpServletRequestBuilder video(byte[] content, String token) {
        return multipart("/api/v1/files").file(new MockMultipartFile("file", "v.mp4", "video/mp4", content))
                .header("Authorization", "Bearer " + token);
    }
}
