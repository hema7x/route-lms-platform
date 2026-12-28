package com.route.lms.course.service;

import com.route.lms.course.entity.Tag;
import com.route.lms.course.repository.TagRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TagService {

    private final TagRepository tags;

    /** Returns the tags with these names and creates the missing ones. */
    @Transactional
    public Set<Tag> findOrCreate(Collection<String> names) {
        Set<String> missing = names.stream().map(TagService::normalize).collect(Collectors.toSet());
        if (missing.isEmpty()) {
            return new HashSet<>();
        }
        Set<Tag> result = new HashSet<>(tags.findByNameIn(missing));
        result.forEach(tag -> missing.remove(tag.getName()));
        missing.forEach(name -> result.add(tags.save(Tag.builder().name(name).build())));
        return result;
    }

    /** Tags are stored in lower case, so Java and java are one tag. */
    public static String normalize(String name) {
        return name.strip().toLowerCase(Locale.ROOT);
    }
}
