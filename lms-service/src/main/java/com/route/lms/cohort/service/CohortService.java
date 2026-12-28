package com.route.lms.cohort.service;

import com.route.lms.cohort.dto.CohortResponse;
import com.route.lms.cohort.dto.CreateCohortRequest;
import com.route.lms.cohort.entity.Cohort;
import com.route.lms.cohort.entity.CohortStatus;
import com.route.lms.cohort.repository.CohortRepository;
import com.route.lms.common.error.ApiException;
import com.route.lms.course.entity.Course;
import com.route.lms.course.entity.CourseStatus;
import com.route.lms.course.repository.CourseRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CohortService {

    private final CohortRepository cohorts;
    private final CourseRepository courses;

    @Transactional
    public CohortResponse open(CreateCohortRequest request) {
        Course course = courses.findById(request.courseId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "COURSE_NOT_FOUND", "Course not found"));
        if (course.getStatus() != CourseStatus.PUBLISHED) {
            throw new ApiException(HttpStatus.CONFLICT, "COURSE_NOT_PUBLISHED",
                    "A cohort can be opened only for a published course");
        }
        return CohortResponse.from(cohorts.save(Cohort.builder()
                .course(course)
                .name(request.name().strip())
                .startDate(request.startDate())
                .endDate(request.endDate())
                .capacity(request.capacity())
                .build()));
    }

    @Transactional
    public CohortResponse changeStatus(Long id, CohortStatus next) {
        Cohort cohort = get(id);
        if (!cohort.getStatus().canChangeTo(next)) {
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_STATUS_CHANGE",
                    "A cohort cannot change from " + cohort.getStatus() + " to " + next);
        }
        cohort.setStatus(next);
        return CohortResponse.from(cohort);
    }

    /** Assignments, submissions and grades are final once the cohort is completed or cancelled. */
    public void requireNotEnded(Cohort cohort) {
        if (cohort.getStatus() == CohortStatus.COMPLETED || cohort.getStatus() == CohortStatus.CANCELLED) {
            throw new ApiException(HttpStatus.CONFLICT, "COHORT_ENDED", "This cohort has ended");
        }
    }

    /** The cohort with its course already loaded, or 404. */
    @Transactional(readOnly = true)
    public Cohort get(Long id) {
        return cohorts.findWithCourseById(id).orElseThrow(CohortService::notFound);
    }

    /** Like get, but of all transactions that enroll in the cohort at the same time, only one can commit. */
    @Transactional
    public Cohort getForEnrollment(Long id) {
        return cohorts.findForEnrollmentById(id).orElseThrow(CohortService::notFound);
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "COHORT_NOT_FOUND", "Cohort not found");
    }
}
