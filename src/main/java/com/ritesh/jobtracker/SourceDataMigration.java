package com.ritesh.jobtracker;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
public class SourceDataMigration implements ApplicationRunner {
    private final ApplicationEntityRepository repository;

    public SourceDataMigration(ApplicationEntityRepository repository) { this.repository = repository; }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        List<ApplicationEntity> candidates = new java.util.ArrayList<>(
                repository.findByUserEditedFalseAndSourceIn(List.of("DIRECT", "")));
        candidates.addAll(repository.findByUserEditedFalseAndSourceIsNull());
        for (ApplicationEntity row : candidates) {
            row.setSource(SourceDetector.detect(row.getSender(), row.getUserEmail()).name());
        }
    }
}
