package com.nova.base.domain.file.repository;

import com.nova.base.domain.file.entity.UploadFile;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UploadFileRepository extends JpaRepository<UploadFile, Long> {

    Optional<UploadFile> findByUuid(UUID uuid);

    boolean existsByStoredPath(String storedPath);
}
