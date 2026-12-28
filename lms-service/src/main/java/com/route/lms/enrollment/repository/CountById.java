package com.route.lms.enrollment.repository;

/** One row of a "count per id" query. */
public record CountById(Long id, Long count) {
}
