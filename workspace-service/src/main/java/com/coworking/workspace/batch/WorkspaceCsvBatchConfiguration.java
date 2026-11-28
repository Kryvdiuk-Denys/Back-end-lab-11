package com.coworking.workspace.batch;

import com.coworking.workspace.entity.Workspace;
import com.coworking.workspace.repository.WorkspaceRepository;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.Step;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.batch.core.launch.support.TaskExecutorJobLauncher;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.item.ItemReader;
import org.springframework.batch.item.ItemWriter;
import org.springframework.batch.item.file.FlatFileItemReader;
import org.springframework.batch.item.file.builder.FlatFileItemReaderBuilder;
import org.springframework.batch.item.file.LineMapper;
import org.springframework.batch.item.file.mapping.BeanWrapperFieldSetMapper;
import org.springframework.batch.item.file.mapping.DefaultLineMapper;
import org.springframework.batch.item.file.transform.DelimitedLineTokenizer;
import org.springframework.batch.item.file.FlatFileParseException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.FileSystemResource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.transaction.PlatformTransactionManager;

@Configuration
public class WorkspaceCsvBatchConfiguration {

    @Bean
    JobLauncher workspaceImportJobLauncher(JobRepository jobRepository,
                                           @Qualifier("workspaceImportTaskExecutor") ThreadPoolTaskExecutor executor) throws Exception {
        TaskExecutorJobLauncher launcher = new TaskExecutorJobLauncher();
        launcher.setJobRepository(jobRepository);
        launcher.setTaskExecutor(executor);
        launcher.afterPropertiesSet();
        return launcher;
    }

    @Bean("workspaceImportTaskExecutor")
    ThreadPoolTaskExecutor workspaceImportTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(3);
        executor.setQueueCapacity(10);
        executor.setThreadNamePrefix("workspace-import-");
        return executor;
    }

    @Bean
    Job workspaceCsvImportJob(JobRepository jobRepository, Step workspaceCsvImportStep,
                              WorkspaceCsvJobListener listener) {
        return new JobBuilder("workspaceCsvImportJob", jobRepository)
                .listener(listener)
                .start(workspaceCsvImportStep)
                .build();
    }

    @Bean
    Step workspaceCsvImportStep(JobRepository jobRepository,
                                @Qualifier("transactionManager") PlatformTransactionManager transactionManager,
                                @Qualifier("workspaceCsvReader") ItemReader<WorkspaceCsvRow> reader,
                                WorkspaceCsvProcessor processor,
                                ItemWriter<Workspace> workspaceCsvWriter,
                                WorkspaceCsvSkipListener skipListener,
                                @Value("${workspace.import.chunk-size:100}") int chunkSize,
                                @Value("${workspace.import.skip-limit:20}") int skipLimit) {
        return new StepBuilder("workspaceCsvImportStep", jobRepository)
                .<WorkspaceCsvRow, Workspace>chunk(chunkSize, transactionManager)
                .reader(reader)
                .processor(processor)
                .writer(workspaceCsvWriter)
                .faultTolerant()
                .skip(FlatFileParseException.class)
                .skip(WorkspaceCsvValidationException.class)
                .skip(DataIntegrityViolationException.class)
                .skipLimit(skipLimit)
                .listener(skipListener)
                .build();
    }

    @Bean
    @org.springframework.batch.core.configuration.annotation.StepScope
    FlatFileItemReader<WorkspaceCsvRow> workspaceCsvReader(
            @Value("#{jobParameters['sourcePath']}") String sourcePath) {
        DelimitedLineTokenizer tokenizer = new DelimitedLineTokenizer();
        tokenizer.setNames("code", "name", "type", "capacity", "hourlyRate", "active");
        tokenizer.setStrict(true);

        BeanWrapperFieldSetMapper<WorkspaceCsvRow> fieldMapper = new BeanWrapperFieldSetMapper<>();
        fieldMapper.setTargetType(WorkspaceCsvRow.class);
        DefaultLineMapper<WorkspaceCsvRow> delegate = new DefaultLineMapper<>();
        delegate.setLineTokenizer(tokenizer);
        delegate.setFieldSetMapper(fieldMapper);
        LineMapper<WorkspaceCsvRow> lineMapper = (line, lineNumber) -> {
            WorkspaceCsvRow row = delegate.mapLine(line, lineNumber);
            row.setLineNumber(lineNumber);
            return row;
        };

        return new FlatFileItemReaderBuilder<WorkspaceCsvRow>()
                .name("workspaceCsvReader")
                .resource(new FileSystemResource(sourcePath))
                .linesToSkip(1)
                .lineMapper(lineMapper)
                .strict(true)
                .build();
    }

    @Bean
    ItemWriter<Workspace> workspaceCsvWriter(WorkspaceRepository workspaceRepository) {
        return chunk -> workspaceRepository.saveAll(chunk.getItems());
    }
}
