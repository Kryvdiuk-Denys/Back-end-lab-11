package com.coworking.common.audit;

import java.time.Instant;

public record AuditHistoryEntry(
        int revision,
        Instant changedAt,
        String changedBy,
        String operation,
        Object entity
) { }
