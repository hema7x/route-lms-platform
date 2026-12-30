package com.route.lms.course.repository;

import com.route.lms.course.entity.Course;
import com.route.lms.course.entity.CourseLevel;
import com.route.lms.course.entity.CourseReview;
import com.route.lms.course.entity.CourseStatus;
import com.route.lms.course.entity.SavedCourse;
import com.route.lms.course.entity.Tag;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.util.Locale;

public final class CourseSpecifications {

    private CourseSpecifications() {
    }

    public static Specification<Course> hasStatus(CourseStatus status) {
        return (course, query, cb) -> cb.equal(course.get("status"), status);
    }

    public static Specification<Course> hasLevel(CourseLevel level) {
        return (course, query, cb) -> cb.equal(course.get("level"), level);
    }

    public static Specification<Course> titleContains(String text) {
        String pattern = "%" + text.toLowerCase(Locale.ROOT).replaceAll("([\\\\%_])", "\\\\$1") + "%";
        return (course, query, cb) -> cb.like(cb.lower(course.get("title")), pattern, '\\');
    }

    public static Specification<Course> hasTag(String name) {
        return (course, query, cb) -> {
            Subquery<Long> tagged = query.subquery(Long.class);
            Root<Course> self = tagged.from(Course.class);
            Join<Course, Tag> tag = self.join("tags");
            tagged.select(self.get("id")).where(cb.equal(tag.get("name"), name));
            return course.get("id").in(tagged);
        };
    }

    public static Specification<Course> savedBy(Long userId) {
        return (course, query, cb) -> {
            Subquery<Long> kept = query.subquery(Long.class);
            Root<SavedCourse> saved = kept.from(SavedCourse.class);
            kept.select(saved.get("course").get("id")).where(cb.equal(saved.get("user").get("id"), userId));
            return course.get("id").in(kept);
        };
    }

    public static Specification<Course> bestRatedFirst() {
        return (course, query, cb) -> {
            if (query.getResultType() == Course.class) {
                Subquery<Double> average = query.subquery(Double.class);
                Root<CourseReview> review = average.from(CourseReview.class);
                average.select(cb.avg(review.get("rating")))
                        .where(cb.equal(review.get("course").get("id"), course.get("id")));
                query.orderBy(cb.desc(cb.coalesce(average, 0.0)), cb.desc(course.get("id")));
            }
            return cb.conjunction();
        };
    }
}
