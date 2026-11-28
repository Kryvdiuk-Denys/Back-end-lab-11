package com.coworking.workspace.dto;

public record WorkspaceImportAccepted(Long executionId, String fileHash, String status) { }
