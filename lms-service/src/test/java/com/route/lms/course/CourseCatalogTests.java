package com.route.lms.course;

import com.route.lms.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import com.route.lms.auth.service.TokenService;
import com.route.lms.user.entity.Role;
import com.route.lms.user.entity.User;
import com.route.lms.user.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
@AutoConfigureMockMvc
@Transactional
class CourseCatalogTests {

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired TokenService tokens;
    @Autowired EntityManager em;

    private String owner;
    private String otherInstructor;
    private String admin;
    private String student;

    @BeforeEach
    void setUp() {
        owner = token("owner", Role.INSTRUCTOR);
        otherInstructor = token("other", Role.INSTRUCTOR);
        admin = token("admin", Role.ADMIN);
        student = token("student", Role.STUDENT);
    }

    @Test
    void createStartsAsDraftOwnedByTheCaller() throws Exception {
        create(owner, "Zz Catalog A", "\" ZzTag \",\"zztag\",\"java\"")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.instructorName").value("Catalog owner"))
                .andExpect(jsonPath("$.tags").value(contains("java", "zztag")));
        create(owner, " Zz Catalog A ", "").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COURSE_TITLE_EXISTS"));
    }

    @Test
    void createChecksRoleAndBody() throws Exception {
        create(student, "Zz Catalog B", "").andExpect(status().isForbidden());
        call(HttpMethod.POST, "", owner, "{\"title\":\" ab \",\"tags\":[\"\"]}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors", hasSize(4)));
        call(HttpMethod.POST, "", owner,
                "{\"title\":\"Zz C\",\"description\":\"d\",\"level\":\"EASY\"}").andExpect(status().isBadRequest());
    }

    @Test
    void onlyTheOwnerOrAnAdminChangesACourse() throws Exception {
        int id = createdId("Zz Catalog D");
        String body = body("Zz Catalog D2", "\"spring\"", null);
        call(HttpMethod.PUT, "/" + id, otherInstructor, body).andExpect(status().isForbidden());
        call(HttpMethod.PATCH, "/" + id + "/publish", otherInstructor, null).andExpect(status().isForbidden());
        lesson(otherInstructor, id, 1).andExpect(status().isForbidden());
        call(HttpMethod.PUT, "/" + id, owner, body).andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Zz Catalog D2"))
                .andExpect(jsonPath("$.tags").value(contains("spring")));
        call(HttpMethod.PUT, "/" + id, admin, body).andExpect(status().isOk());
        call(HttpMethod.PUT, "/999999999", admin, body).andExpect(status().isNotFound());
    }

    @Test
    void lessonOrderIsUniqueWithinACourse() throws Exception {
        int id = createdId("Zz Catalog E");
        lesson(owner, id, 1).andExpect(status().isCreated());
        lesson(owner, id, 1).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("LESSON_ORDER_EXISTS"));
        lesson(owner, id, 0).andExpect(status().isBadRequest());
    }

    @Test
    void statusFollowsDraftPublishedArchived() throws Exception {
        int id = createdId("Zz Catalog F");
        call(HttpMethod.PATCH, "/" + id + "/publish", owner, null).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("COURSE_HAS_NO_LESSONS"));
        call(HttpMethod.PATCH, "/" + id + "/archive", owner, null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COURSE_NOT_PUBLISHED"));
        lesson(owner, id, 1);
        call(HttpMethod.PATCH, "/" + id + "/publish", owner, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PUBLISHED"));
        call(HttpMethod.PATCH, "/" + id + "/publish", owner, null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COURSE_NOT_DRAFT"));
        call(HttpMethod.PATCH, "/" + id + "/archive", owner, null).andExpect(status().isOk());
        call(HttpMethod.PUT, "/" + id, owner, body("Zz Catalog F2", "", null)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COURSE_ARCHIVED"));
        lesson(owner, id, 2).andExpect(status().isConflict());
    }

    @Test
    void prerequisiteMustExistAndNotFormACycle() throws Exception {
        int first = createdId("Zz Catalog G1");
        int second = createdId("Zz Catalog G2");
        call(HttpMethod.PUT, "/" + second, owner, body("Zz Catalog G2", "", first)).andExpect(status().isOk())
                .andExpect(jsonPath("$.prerequisiteId").value(first));
        call(HttpMethod.PUT, "/" + first, owner, body("Zz Catalog G1", "", second))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("PREREQUISITE_CYCLE"));
        call(HttpMethod.PUT, "/" + first, owner, body("Zz Catalog G1", "", 999999999))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("PREREQUISITE_NOT_FOUND"));
    }

    @Test
    void priceAndFullDescriptionAreSavedAndChecked() throws Exception {
        int id = createdId("Zz Catalog P");
        String full = "{\"title\":\"Zz Catalog P\",\"description\":\"d\",\"level\":\"BEGINNER\",\"price\":%s,"
                + "\"about\":\" All of it \",\"audience\":[\"Beginners\"],\"requirements\":[\"A laptop\"]}";
        call(HttpMethod.GET, "/" + id, owner, null).andExpect(jsonPath("$.price").value(0))
                .andExpect(jsonPath("$.about").isEmpty()).andExpect(jsonPath("$.audience").isEmpty());
        call(HttpMethod.PUT, "/" + id, owner, full.formatted("-1")).andExpect(status().isBadRequest());
        call(HttpMethod.PUT, "/" + id, owner, full.formatted("10.999")).andExpect(status().isBadRequest());
        call(HttpMethod.PUT, "/" + id, owner, full.formatted("1200.50")).andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(1200.5))
                .andExpect(jsonPath("$.about").value("All of it"))
                .andExpect(jsonPath("$.audience[0]").value("Beginners"))
                .andExpect(jsonPath("$.requirements[0]").value("A laptop"));
    }

    @Test
    void detailsOrderLessonsAndHideDrafts() throws Exception {
        int id = createdId("Zz Catalog H");
        lesson(owner, id, 2);
        lesson(owner, id, 1);
        em.flush();
        em.clear();
        call(HttpMethod.GET, "/" + id, student, null).andExpect(status().isNotFound());
        call(HttpMethod.GET, "/" + id, otherInstructor, null).andExpect(status().isNotFound());
        call(HttpMethod.GET, "/" + id, owner, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.lessons[*].orderIndex").value(contains(1, 2)))
                .andExpect(jsonPath("$.tags").value(contains("java", "zz-tag")));
        call(HttpMethod.PATCH, "/" + id + "/publish", owner, null);
        call(HttpMethod.GET, "/" + id, student, null).andExpect(status().isOk());
        call(HttpMethod.GET, "/abc", student, null).andExpect(status().isBadRequest());
    }

    @Test
    void detailsUseOneQuery() throws Exception {
        int id = createdId("Zz Catalog I");
        for (int order = 1; order <= 3; order++) {
            lesson(owner, id, order);
        }
        em.flush();
        em.clear();
        Statistics statistics = em.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        call(HttpMethod.GET, "/" + id, owner, null).andExpect(jsonPath("$.lessons", hasSize(3)))
                .andExpect(jsonPath("$.tags", hasSize(2)));
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(1);
    }

    @Test
    void listFiltersSortsAndPagesPublishedCourses() throws Exception {
        published("Zz List b_1");
        published("zz list A%1");
        published("Zz List C1");
        createdId("Zz List draft");

        search("q=ZZ LIST&sort=title").andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].title").value(contains("zz list A%1", "Zz List b_1", "Zz List C1")))
                .andExpect(jsonPath("$.page").value(0)).andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.totalItems").value(3)).andExpect(jsonPath("$.totalPages").value(1));
        search("q=zz list&sort=newest&size=2").andExpect(jsonPath("$.items[0].title").value("Zz List C1"))
                .andExpect(jsonPath("$.totalPages").value(2));
        search("q=zz list&size=2&page=1").andExpect(jsonPath("$.items", hasSize(1)));
        search("q=b_").andExpect(jsonPath("$.items[*].title").value(contains("Zz List b_1")));
        search("tag=ZZ-Tag&level=BEGINNER").andExpect(jsonPath("$.totalItems").value(3));
        search("tag=zz-tag&level=ADVANCED").andExpect(jsonPath("$.totalItems").value(0));
    }

    @Test
    void listRejectsInvalidParameters() throws Exception {
        for (String query : new String[]{"size=51", "size=0", "page=-1", "sort=price", "level=EASY", "page=x"}) {
            search(query).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors[0].field").value(query.split("=")[0]));
        }
        mvc.perform(request(HttpMethod.GET, "/api/v1/courses")).andExpect(status().isUnauthorized());
    }

    private void published(String title) throws Exception {
        int id = createdId(title);
        lesson(owner, id, 1);
        call(HttpMethod.PATCH, "/" + id + "/publish", owner, null).andExpect(status().isOk());
    }

    private int createdId(String title) throws Exception {
        return JsonPath.read(create(owner, title, "\"java\",\"zz-tag\"").andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "$.id");
    }

    private ResultActions create(String token, String title, String tags) throws Exception {
        return call(HttpMethod.POST, "", token, body(title, tags, null));
    }

    private ResultActions lesson(String token, int courseId, int order) throws Exception {
        return call(HttpMethod.POST, "/" + courseId + "/lessons", token,
                "{\"title\":\"L\",\"content\":\"text\",\"orderIndex\":%d,\"durationMinutes\":5}".formatted(order));
    }

    private ResultActions search(String query) throws Exception {
        return call(HttpMethod.GET, "?" + query, student, null);
    }

    private ResultActions call(HttpMethod method, String path, String token, String json) throws Exception {
        String[] parts = path.split("\\?");
        var request = request(method, "/api/v1/courses" + parts[0]).header("Authorization", "Bearer " + token);
        if (parts.length > 1) {
            for (String pair : parts[1].split("&")) {
                request.param(pair.split("=")[0], pair.split("=")[1]);
            }
        }
        if (json != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        return mvc.perform(request);
    }

    private static String body(String title, String tags, Integer prerequisiteId) {
        return "{\"title\":\"%s\",\"description\":\"d\",\"level\":\"BEGINNER\",\"tags\":[%s],\"prerequisiteId\":%s}"
                .formatted(title, tags, prerequisiteId);
    }

    private String token(String name, Role role) {
        return tokens.issueAccessToken(users.saveAndFlush(User.builder().fullName("Catalog " + name)
                .email("catalog-" + name + "@example.test").password("unused").role(role).build()));
    }
}
