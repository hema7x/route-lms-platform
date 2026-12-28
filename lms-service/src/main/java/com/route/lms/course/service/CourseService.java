package com.route.lms.course.service;

import com.route.lms.common.config.CacheConfig;
import com.route.lms.common.dto.PageResponse;
import com.route.lms.common.error.ApiException;
import com.route.lms.common.security.AuthenticatedUser;
import com.route.lms.course.dto.CourseDetailsResponse;
import com.route.lms.course.dto.CourseRequest;
import com.route.lms.course.dto.CourseSearch;
import com.route.lms.course.dto.CourseSummaryResponse;
import com.route.lms.course.dto.LessonRequest;
import com.route.lms.course.dto.LessonResponse;
import com.route.lms.course.entity.Course;
import com.route.lms.course.entity.CourseStatus;
import com.route.lms.course.entity.Lesson;
import com.route.lms.course.repository.CourseRepository;
import com.route.lms.course.repository.CourseSpecifications;
import com.route.lms.course.repository.LessonRepository;
import com.route.lms.user.entity.Role;
import com.route.lms.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class CourseService {

    private final CourseRepository courses;
    private final LessonRepository lessons;
    private final UserRepository users;
    private final TagService tagService;
    private final CourseReader reader;

    @Transactional
    public CourseDetailsResponse create(CourseRequest request, AuthenticatedUser user) {
        Course course = Course.builder().instructor(users.findById(user.id()).orElseThrow()).build();
        apply(request, course);
        return save(course);
    }

    @CacheEvict(cacheNames = CacheConfig.COURSES, key = "#id")
    @Transactional
    public CourseDetailsResponse update(Long id, CourseRequest request, AuthenticatedUser user) {
        Course course = findEditable(id, user);
        apply(request, course);
        return save(course);
    }

    @CacheEvict(cacheNames = CacheConfig.COURSES, key = "#courseId")
    @Transactional
    public LessonResponse addLesson(Long courseId, LessonRequest request, AuthenticatedUser user) {
        Course course = findEditable(courseId, user);
        if (lessons.existsByCourseIdAndOrderIndex(courseId, request.orderIndex())) {
            throw duplicateOrder();
        }
        Lesson lesson = Lesson.builder().course(course).title(request.title().strip()).content(request.content())
                .orderIndex(request.orderIndex()).durationMinutes(request.durationMinutes()).build();
        try {
            return LessonResponse.from(lessons.saveAndFlush(lesson));
        } catch (DataIntegrityViolationException e) {
            // Two requests passed the check together; the unique constraint stopped one.
            throw duplicateOrder();
        }
    }

    @CacheEvict(cacheNames = CacheConfig.COURSES, key = "#id")
    @Transactional
    public CourseDetailsResponse publish(Long id, AuthenticatedUser user) {
        Course course = findOwned(id, user);
        if (course.getStatus() != CourseStatus.DRAFT) {
            throw new ApiException(HttpStatus.CONFLICT, "COURSE_NOT_DRAFT", "Only a draft course can be published");
        }
        if (!lessons.existsByCourseId(id)) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "COURSE_HAS_NO_LESSONS",
                    "Add at least one lesson before publishing");
        }
        course.setStatus(CourseStatus.PUBLISHED);
        return save(course);
    }

    @CacheEvict(cacheNames = CacheConfig.COURSES, key = "#id")
    @Transactional
    public CourseDetailsResponse archive(Long id, AuthenticatedUser user) {
        Course course = findOwned(id, user);
        if (course.getStatus() != CourseStatus.PUBLISHED) {
            throw new ApiException(HttpStatus.CONFLICT, "COURSE_NOT_PUBLISHED",
                    "Only a published course can be archived");
        }
        course.setStatus(CourseStatus.ARCHIVED);
        return save(course);
    }

    /** A draft is visible only to its instructor and admins. For others it does not exist. */
    public CourseDetailsResponse details(Long id, AuthenticatedUser user) {
        CourseDetailsResponse course = reader.load(id);
        if (course.status() == CourseStatus.DRAFT && !mayManage(course.instructorId(), user)) {
            throw CourseReader.notFound();
        }
        return course;
    }

    @Transactional(readOnly = true)
    public PageResponse<CourseSummaryResponse> search(CourseSearch search) {
        Specification<Course> filter = CourseSpecifications.hasStatus(CourseStatus.PUBLISHED);
        if (StringUtils.hasText(search.q())) {
            filter = filter.and(CourseSpecifications.titleContains(search.q().strip()));
        }
        if (search.level() != null) {
            filter = filter.and(CourseSpecifications.hasLevel(search.level()));
        }
        if (StringUtils.hasText(search.tag())) {
            filter = filter.and(CourseSpecifications.hasTag(TagService.normalize(search.tag())));
        }
        // The id makes the order stable, so no course is repeated or skipped between pages.
        Sort sort = search.sort().equals("title")
                ? Sort.by(Sort.Order.asc("title").ignoreCase(), Sort.Order.asc("id"))
                : Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));
        return PageResponse.from(courses.findAll(filter, PageRequest.of(search.page(), search.size(), sort))
                .map(CourseSummaryResponse::from));
    }

    private void apply(CourseRequest request, Course course) {
        course.setTitle(request.title());
        course.setDescription(request.description());
        course.setLevel(request.level());
        course.setPrerequisite(findPrerequisite(request.prerequisiteId(), course));
        course.setTags(tagService.findOrCreate(request.tags()));
    }

    private Course findPrerequisite(Long prerequisiteId, Course course) {
        if (prerequisiteId == null) {
            return null;
        }
        Course prerequisite = courses.findById(prerequisiteId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "PREREQUISITE_NOT_FOUND",
                        "The prerequisite course does not exist"));
        // Courses that require each other could never be taken.
        for (Course c = prerequisite; c != null; c = c.getPrerequisite()) {
            if (c.getId().equals(course.getId())) {
                throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "PREREQUISITE_CYCLE",
                        "A course cannot require itself, directly or through other courses");
            }
        }
        return prerequisite;
    }

    private CourseDetailsResponse save(Course course) {
        String title = course.getTitle();
        try {
            return CourseDetailsResponse.from(courses.saveAndFlush(course));
        } catch (DataIntegrityViolationException e) {
            // The title is the only value here that a valid request can repeat.
            throw new ApiException(HttpStatus.CONFLICT, "COURSE_TITLE_EXISTS",
                    "A course named \"" + title + "\" already exists");
        }
    }

    private Course findEditable(Long id, AuthenticatedUser user) {
        Course course = findOwned(id, user);
        if (course.getStatus() == CourseStatus.ARCHIVED) {
            throw new ApiException(HttpStatus.CONFLICT, "COURSE_ARCHIVED", "An archived course cannot be changed");
        }
        return course;
    }

    private Course findOwned(Long id, AuthenticatedUser user) {
        Course course = courses.findById(id).orElseThrow(CourseReader::notFound);
        if (!mayManage(course.getInstructor().getId(), user)) {
            throw new AccessDeniedException("Not the instructor of course " + id);
        }
        return course;
    }

    private static boolean mayManage(Long instructorId, AuthenticatedUser user) {
        return user.role() == Role.ADMIN || instructorId.equals(user.id());
    }

    private static ApiException duplicateOrder() {
        return new ApiException(HttpStatus.CONFLICT, "LESSON_ORDER_EXISTS",
                "The course already has a lesson with this orderIndex");
    }
}
