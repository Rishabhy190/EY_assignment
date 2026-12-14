package com.hybridtrack.it;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Integration tests run the whole application against a real PostgreSQL (Testcontainers), so Flyway
 * migrations, native SQL and constraints are exercised exactly as in production.
 * One container is shared by all test classes (singleton pattern) to keep the suite fast.
 */
@SpringBootTest(properties = {
        "hybridtrack.security.jwt-secret=integration-test-secret-at-least-32-bytes",
        "hybridtrack.rate-limit.pings-per-minute=1000",
        "hybridtrack.rate-limit.logins-per-minute=1000"
})
@AutoConfigureMockMvc
abstract class AbstractIntegrationTest {

    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    static {
        POSTGRES.start();
    }

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected TestFixtures fixtures;
}
