package com.coworking.workspace.dto;

public record WorkspaceImportStatus(
        Long executionId,
        String jobName,
        String status,
        long readCount,
        long writeCount,
        long filterCount,
        long skipCount,
        String error
) { }
