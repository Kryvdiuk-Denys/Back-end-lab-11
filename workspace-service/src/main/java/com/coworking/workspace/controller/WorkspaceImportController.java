package com.coworking.workspace.controller;

import com.coworking.workspace.dto.WorkspaceImportAccepted;
import com.coworking.workspace.dto.WorkspaceImportStatus;
import com.coworking.workspace.service.WorkspaceCsvImportService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/admin/workspaces/import")
@PreAuthorize("hasRole('ADMIN')")
public class WorkspaceImportController {

    private final WorkspaceCsvImportService importService;

    public WorkspaceImportController(WorkspaceCsvImportService importService) { this.importService = importService; }

    @PostMapping
    public ResponseEntity<WorkspaceImportAccepted> start(@RequestPart("file") MultipartFile file,
                                                         @RequestParam(defaultValue = "false") boolean force) {
        return ResponseEntity.accepted().body(importService.start(file, force));
    }

    @GetMapping("/{executionId}")
    public WorkspaceImportStatus status(@PathVariable Long executionId) {
        return importService.status(executionId);
    }
}
