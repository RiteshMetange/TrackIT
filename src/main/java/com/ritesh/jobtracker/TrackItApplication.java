package com.ritesh.jobtracker;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import java.nio.file.Path;

@SpringBootApplication
public class TrackItApplication {
    public static void main(String[] args) {
        SpringApplication.run(TrackItApplication.class, args);
    }

    @Bean
    ApplicationCsvStore applicationCsvStore(@Value("${trackit.csv.path:applications.csv}") String path) {
        return new ApplicationCsvStore(Path.of(path));
    }

    @Bean
    AllowedEmails allowedEmails(@Value("${ALLOWED_EMAILS:}") String value) {
        return new AllowedEmails(value);
    }
}
