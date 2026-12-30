package com.route.lms.course.repository;

import com.route.lms.course.entity.CourseReview;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;

public interface CourseReviewRepository extends JpaRepository<CourseReview, Long> {

    @EntityGraph(attributePaths = "student")
    List<CourseReview> findByCourseIdOrderByIdDesc(Long courseId);

    boolean existsByCourseIdAndStudentId(Long courseId, Long studentId);

    @Query("""
            select new com.route.lms.course.repository.CourseRating(r.course.id, avg(r.rating), count(r))
            from CourseReview r where r.course.id in :courseIds group by r.course.id""")
    List<CourseRating> rate(Collection<Long> courseIds);

    @Query("select avg(r.rating) from CourseReview r where r.course.instructor.id = :instructorId")
    Double averageOf(Long instructorId);
}
