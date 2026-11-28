package com.coworking.workspace.batch;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.SkipListener;
import org.springframework.batch.item.file.FlatFileParseException;
import org.springframework.stereotype.Component;

@Component
public class WorkspaceCsvSkipListener implements SkipListener<WorkspaceCsvRow, com.coworking.workspace.entity.Workspace> {

    private static final Logger log = LoggerFactory.getLogger(WorkspaceCsvSkipListener.class);

    @Override
    public void onSkipInRead(Throwable throwable) {
        if (throwable instanceof FlatFileParseException parseException) {
            log.warn("CSV import skipped line {}: {}", parseException.getLineNumber(), parseException.getMessage());
        } else {
            log.warn("CSV import skipped unreadable row: {}", throwable.getMessage());
        }
    }

    @Override
    public void onSkipInWrite(com.coworking.workspace.entity.Workspace item, Throwable throwable) {
        log.warn("CSV import skipped workspace {} during write: {}", item.getCode(), throwable.getMessage());
    }

    @Override
    public void onSkipInProcess(WorkspaceCsvRow item, Throwable throwable) {
        log.warn("CSV import skipped line {}: {}", item.getLineNumber(), throwable.getMessage());
    }
}
