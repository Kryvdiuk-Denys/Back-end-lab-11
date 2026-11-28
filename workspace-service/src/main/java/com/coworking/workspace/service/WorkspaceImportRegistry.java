package com.coworking.workspace.service;

import com.coworking.workspace.controller.DuplicateImportException;
import com.coworking.workspace.entity.WorkspaceImport;
import com.coworking.workspace.repository.WorkspaceImportRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WorkspaceImportRegistry {

    private final WorkspaceImportRepository repository;

    public WorkspaceImportRegistry(WorkspaceImportRepository repository) { this.repository = repository; }

    @Transactional
    public WorkspaceImport prepare(String fileHash, String filename, boolean force) {
        WorkspaceImport current = repository.findByFileHashForUpdate(fileHash).orElse(null);
        if (current != null) {
            if (!force) throw new DuplicateImportException("This file was already imported; use force=true to rerun it");
            if ("STARTING".equals(current.getStatus()) || "STARTED".equals(current.getStatus())) {
                throw new DuplicateImportException("An import of this file is already running");
            }
            current.setOriginalFilename(filename);
            current.setExecutionId(null);
            current.setStatus("STARTING");
            return repository.save(current);
        }

        WorkspaceImport record = new WorkspaceImport();
        record.setFileHash(fileHash);
        record.setOriginalFilename(filename);
        record.setStatus("STARTING");
        return repository.saveAndFlush(record);
    }

    @Transactional
    public void started(Long importId, Long executionId) {
        WorkspaceImport record = get(importId);
        record.setExecutionId(executionId);
        record.setStatus("STARTED");
    }

    @Transactional
    public void finished(Long importId, Long executionId, String status) {
        WorkspaceImport record = get(importId);
        record.setExecutionId(executionId);
        record.setStatus(status);
    }

    @Transactional
    public void launchFailed(Long importId) {
        if (importId == null) return;
        repository.findById(importId).ifPresent(record -> record.setStatus("FAILED"));
    }

    private WorkspaceImport get(Long id) {
        return repository.findById(id).orElseThrow(() -> new IllegalStateException("Import registry row not found: " + id));
    }
}
