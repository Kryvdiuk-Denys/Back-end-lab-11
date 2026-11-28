package com.coworking.workspace.controller;

import com.coworking.common.audit.AuditHistoryEntry;
import com.coworking.workspace.service.WorkspaceAuditHistoryService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/audit")
@PreAuthorize("hasRole('ADMIN')")
public class WorkspaceAuditHistoryController {

    private final WorkspaceAuditHistoryService historyService;

    public WorkspaceAuditHistoryController(WorkspaceAuditHistoryService historyService) { this.historyService = historyService; }

    @GetMapping("/{entityType}/{id}")
    public List<AuditHistoryEntry> history(@PathVariable String entityType, @PathVariable Long id) {
        return historyService.history(entityType, id);
    }
}
