package com.banking.integration;

import org.junit.jupiter.api.BeforeAll;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Base class for tests that need a REAL MySQL 8 (row locks, unique indexes, CHECK constraints).
 * H2 is intentionally NOT used. The tests are skipped (not failed) when DB_PASSWORD is not set or MySQL
 * is unreachable, so `mvn test` stays green on machines without a database. Set DB_PASSWORD to run them.
 * They use the separate schema banking_test_db (override with DB_TEST_NAME).
 */
@SpringBootTest(properties = "app.jwt.secret=integration-test-only-secret-key-0123456789abcdef")
@ActiveProfiles("test")
public abstract class AbstractMySqlIntegrationTest {

    @BeforeAll
    static void requireMySql() {
        String password = System.getenv("DB_PASSWORD");
        assumeTrue(password != null && !password.isBlank(), "DB_PASSWORD not set - skipping MySQL integration tests");
        String url = "jdbc:mysql://" + env("DB_HOST", "localhost") + ":" + env("DB_PORT", "3306")
                + "/?useSSL=false&allowPublicKeyRetrieval=true";
        try (Connection ignored = DriverManager.getConnection(url, env("DB_USERNAME", "root"), password)) {
            // reachable
        } catch (SQLException e) {
            assumeTrue(false, "MySQL not reachable - skipping integration tests: " + e.getMessage());
        }
    }

    private static String env(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value;
    }
}
