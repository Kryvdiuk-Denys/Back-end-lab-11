package com.coworking.workspace.repository;

import com.coworking.workspace.entity.WorkspaceImport;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.Optional;

public interface WorkspaceImportRepository extends JpaRepository<WorkspaceImport, Long> {
    Optional<WorkspaceImport> findByFileHash(String fileHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from WorkspaceImport i where i.fileHash = :fileHash")
    Optional<WorkspaceImport> findByFileHashForUpdate(@Param("fileHash") String fileHash);
}
