package com.route.lms.course.repository;

import com.route.lms.course.entity.SavedCourse;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.Set;

public interface SavedCourseRepository extends JpaRepository<SavedCourse, Long> {

    boolean existsByCourseIdAndUserId(Long courseId, Long userId);

    @Query("select s.course.id from SavedCourse s where s.user.id = :userId and s.course.id in :courseIds")
    Set<Long> findSaved(Long userId, Collection<Long> courseIds);

    @Modifying
    @Query("delete from SavedCourse s where s.course.id = :courseId and s.user.id = :userId")
    void remove(Long courseId, Long userId);
}
