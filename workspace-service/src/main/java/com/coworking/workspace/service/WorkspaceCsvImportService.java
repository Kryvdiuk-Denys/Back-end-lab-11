package com.coworking.workspace.service;

import com.coworking.workspace.controller.DuplicateImportException;
import com.coworking.workspace.ResourceNotFoundException;
import com.coworking.workspace.dto.WorkspaceImportAccepted;
import com.coworking.workspace.dto.WorkspaceImportStatus;
import com.coworking.workspace.entity.WorkspaceImport;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobParameters;
import org.springframework.batch.core.JobParametersBuilder;
import org.springframework.batch.core.explore.JobExplorer;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;

@Service
public class WorkspaceCsvImportService {

    private final WorkspaceImportRegistry registry;
    private final JobLauncher jobLauncher;
    private final JobExplorer jobExplorer;
    private final Job importJob;
    private final Path importDirectory;

    public WorkspaceCsvImportService(WorkspaceImportRegistry registry,
                                     @Qualifier("workspaceImportJobLauncher") JobLauncher jobLauncher,
                                     JobExplorer jobExplorer,
                                     @Qualifier("workspaceCsvImportJob") Job importJob,
                                     @Value("${workspace.import.directory:./data/workspace-imports}") String importDirectory) {
        this.registry = registry;
        this.jobLauncher = jobLauncher;
        this.jobExplorer = jobExplorer;
        this.importJob = importJob;
        this.importDirectory = Paths.get(importDirectory).toAbsolutePath().normalize();
    }

    public WorkspaceImportAccepted start(MultipartFile upload, boolean force) {
        String filename = safeFilename(upload);
        Path source = null;
        Long importId = null;
        try {
            if (upload.isEmpty()) throw new IllegalArgumentException("CSV file is empty");
            Files.createDirectories(importDirectory);
            source = importDirectory.resolve(UUID.randomUUID() + ".csv").normalize();
            if (!source.startsWith(importDirectory)) throw new IllegalArgumentException("Invalid import destination");
            try (InputStream input = upload.getInputStream()) {
                Files.copy(input, source);
            }
            String hash = sha256(source);
            WorkspaceImport registryRecord;
            try {
                registryRecord = registry.prepare(hash, filename, force);
            } catch (DataIntegrityViolationException race) {
                throw new DuplicateImportException("This file was already submitted for import");
            }
            importId = registryRecord.getId();
            String rerunToken = force ? UUID.randomUUID().toString() : "initial";
            JobParameters parameters = new JobParametersBuilder()
                    .addString("fileHash", hash, true)
                    .addString("rerunToken", rerunToken, true)
                    .addString("sourcePath", source.toString(), false)
                    .addLong("workspaceImportId", importId, false)
                    .toJobParameters();
            JobExecution execution = jobLauncher.run(importJob, parameters);
            return new WorkspaceImportAccepted(execution.getId(), hash, execution.getStatus().name());
        } catch (DuplicateImportException | IllegalArgumentException exception) {
            deleteQuietly(source);
            throw exception;
        } catch (Exception exception) {
            registry.launchFailed(importId);
            deleteQuietly(source);
            throw new IllegalStateException("Could not start workspace CSV import: " + exception.getMessage(), exception);
        }
    }

    public WorkspaceImportStatus status(Long executionId) {
        JobExecution execution = jobExplorer.getJobExecution(executionId);
        if (execution == null) throw new ResourceNotFoundException("Import execution not found: " + executionId);
        long read = 0, write = 0, filtered = 0, skipped = 0;
        for (var step : execution.getStepExecutions()) {
            read += step.getReadCount();
            write += step.getWriteCount();
            filtered += step.getFilterCount();
            skipped += step.getReadSkipCount() + step.getProcessSkipCount() + step.getWriteSkipCount();
        }
        String error = execution.getAllFailureExceptions().stream()
                .map(Throwable::getMessage).filter(message -> message != null && !message.isBlank())
                .reduce((first, next) -> first + "; " + next).orElse(null);
        return new WorkspaceImportStatus(executionId, execution.getJobInstance().getJobName(),
                execution.getStatus().name(), read, write, filtered, skipped, error);
    }

    private static String safeFilename(MultipartFile upload) {
        String filename = upload.getOriginalFilename();
        if (filename == null || filename.isBlank() || filename.length() > 255
                || filename.contains("/") || filename.contains("\\") || filename.contains(":")
                || filename.contains("..") || filename.chars().anyMatch(Character::isISOControl)
                || !filename.toLowerCase(Locale.ROOT).endsWith(".csv")) {
            throw new IllegalArgumentException("Filename must be a simple .csv name without path components");
        }
        return filename;
    }

    private static String sha256(Path path) throws IOException, NoSuchAlgorithmException {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream input = Files.newInputStream(path)) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) >= 0) digest.update(buffer, 0, count);
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private static void deleteQuietly(Path path) {
        if (path == null) return;
        try { Files.deleteIfExists(path); } catch (IOException ignored) { }
    }
}
