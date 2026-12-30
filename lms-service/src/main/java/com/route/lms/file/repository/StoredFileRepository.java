package com.route.lms.file.repository;

import com.route.lms.file.entity.StoredFile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface StoredFileRepository extends JpaRepository<StoredFile, Long> {

    Optional<StoredFile> findByIdAndOwnerId(Long id, Long ownerId);
}
