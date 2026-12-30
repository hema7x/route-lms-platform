package com.route.lms.assignment.controller;

import com.route.lms.assignment.dto.AssignmentPageResponse;
import com.route.lms.assignment.dto.StudentAssignment;
import com.route.lms.assignment.dto.TeachingAssignment;
import com.route.lms.assignment.service.AssignmentBoardService;
import com.route.lms.common.security.AuthenticatedUser;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class AssignmentBoardController {

    private final AssignmentBoardService boardService;

    @GetMapping("/assignments/mine")
    @PreAuthorize("hasRole('STUDENT')")
    public List<StudentAssignment> mine(@AuthenticationPrincipal AuthenticatedUser user) {
        return boardService.ofStudent(user.id());
    }

    @GetMapping("/teaching/assignments")
    @PreAuthorize("hasRole('INSTRUCTOR')")
    public List<TeachingAssignment> teaching(@AuthenticationPrincipal AuthenticatedUser user) {
        return boardService.ofInstructor(user.id());
    }

    @GetMapping("/assignments/{id}")
    public AssignmentPageResponse page(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        return boardService.page(id, user);
    }
}
