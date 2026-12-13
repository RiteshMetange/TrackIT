package com.ritesh.jobtracker;

import com.zaxxer.hikari.HikariDataSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

import javax.sql.DataSource;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

@Configuration
public class NeonDataSourceConfiguration {
    @Bean
    DataSource dataSource(Environment environment) {
        String explicitSpringUrl = environment.getProperty("spring.datasource.url");
        String configuredUrl = clean(environment.getProperty("DB_URL"));
        String neonUrl = clean(environment.getProperty("DATABASE_URL"));
        String username = clean(environment.getProperty("DB_USERNAME"));
        String password = clean(environment.getProperty("DB_PASSWORD"));
        String jdbcUrl;

        if (explicitSpringUrl != null && !explicitSpringUrl.isBlank()) {
            jdbcUrl = explicitSpringUrl.trim();
        } else if (configuredUrl != null && !configuredUrl.isBlank()) {
            jdbcUrl = configuredUrl.trim();
        } else if (neonUrl != null && !neonUrl.isBlank()) {
            URI uri = URI.create(neonUrl.trim());
            if (!"postgresql".equalsIgnoreCase(uri.getScheme()) && !"postgres".equalsIgnoreCase(uri.getScheme())) {
                throw new IllegalStateException("DATABASE_URL must use the PostgreSQL connection format.");
            }
            jdbcUrl = "jdbc:postgresql://" + uri.getHost() + (uri.getPort() >= 0 ? ":" + uri.getPort() : "")
                    + (uri.getRawPath() == null ? "" : uri.getRawPath())
                    + (uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery());
            if ((username == null || username.isBlank()) && uri.getRawUserInfo() != null) {
                String[] userInfo = uri.getRawUserInfo().split(":", 2);
                username = decode(userInfo[0]);
                if (password == null && userInfo.length > 1) password = decode(userInfo[1]);
            }
        } else {
            jdbcUrl = "jdbc:postgresql://localhost:5432/trackit";
        }

        HikariDataSource dataSource = new HikariDataSource();
        dataSource.setJdbcUrl(jdbcUrl);
        String driver = environment.getProperty("spring.datasource.driver-class-name");
        if (driver != null && !driver.isBlank()) dataSource.setDriverClassName(driver);
        else if (jdbcUrl.startsWith("jdbc:postgresql:")) dataSource.setDriverClassName("org.postgresql.Driver");
        if (username == null) username = clean(environment.getProperty("spring.datasource.username"));
        if (password == null) password = clean(environment.getProperty("spring.datasource.password"));
        if (username != null && !username.isBlank()) dataSource.setUsername(username);
        if (password != null) dataSource.setPassword(password);
        return dataSource;
    }

    private static String decode(String value) {
        return URLDecoder.decode(value.replace("+", "%2B"), StandardCharsets.UTF_8);
    }

    private static String clean(String value) {
        if (value == null) return null;
        String result=value.trim();
        if (result.length() >= 2 && ((result.startsWith("\"") && result.endsWith("\"")) || (result.startsWith("'") && result.endsWith("'")))) result=result.substring(1,result.length()-1);
        return result;
    }
}
