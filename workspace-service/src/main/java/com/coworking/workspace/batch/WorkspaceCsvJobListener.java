package com.coworking.workspace.batch;

import com.coworking.workspace.service.WorkspaceImportRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobExecutionListener;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

@Component
public class WorkspaceCsvJobListener implements JobExecutionListener {

    private static final Logger log = LoggerFactory.getLogger(WorkspaceCsvJobListener.class);
    private final WorkspaceImportRegistry registry;

    public WorkspaceCsvJobListener(WorkspaceImportRegistry registry) { this.registry = registry; }

    @Override
    public void beforeJob(JobExecution jobExecution) {
        setImportIdentity();
        Long importId = jobExecution.getJobParameters().getLong("workspaceImportId");
        registry.started(importId, jobExecution.getId());
    }

    @Override
    public void afterJob(JobExecution jobExecution) {
        try {
            setImportIdentity();
            Long importId = jobExecution.getJobParameters().getLong("workspaceImportId");
            registry.finished(importId, jobExecution.getId(), jobExecution.getStatus().name());
            String sourcePath = jobExecution.getJobParameters().getString("sourcePath");
            if (sourcePath != null) Files.deleteIfExists(Path.of(sourcePath));
        } catch (Exception exception) {
            log.error("Could not finalize CSV import {}: {}", jobExecution.getId(), exception.getMessage(), exception);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private static void setImportIdentity() {
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new UsernamePasswordAuthenticationToken(
                "csv-import", "", List.of(new SimpleGrantedAuthority("ROLE_SYSTEM"))));
        SecurityContextHolder.setContext(context);
    }
}
