package com.route.lms.lesson.repository;

import com.route.lms.lesson.entity.LessonPost;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface LessonPostRepository extends JpaRepository<LessonPost, Long> {

    @EntityGraph(attributePaths = "author")
    List<LessonPost> findByLessonIdOrderByIdAsc(Long lessonId);

    long countByLessonIdAndParentIsNull(Long lessonId);

    @Query("""
            select p from LessonPost p join fetch p.author join fetch p.lesson
            where p.parent is null and p.lesson.course.instructor.id = :instructorId
              and not exists (select 1 from LessonPost r where r.parent = p and r.author.id = :instructorId)
            order by p.id desc""")
    List<LessonPost> findUnanswered(Long instructorId, Limit limit);
}
