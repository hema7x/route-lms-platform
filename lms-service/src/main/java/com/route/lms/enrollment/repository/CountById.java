package com.route.lms.enrollment.repository;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public record CountById(Long id, Long count) {

    public static Map<Long, Long> toMap(List<CountById> counts) {
        return counts.stream().collect(Collectors.toMap(CountById::id, CountById::count));
    }
}
