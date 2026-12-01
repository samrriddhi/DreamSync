package com.dreamsync.repository;

import com.dreamsync.entity.User;
import com.dreamsync.enums.Role;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.dao.DataIntegrityViolationException;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "RUN_POSTGRES_TESTS", matches = "true")
@DataJpaTest(properties = {
    "spring.datasource.url=jdbc:postgresql://localhost:5432/dreamsync_test",
    "spring.datasource.username=dreamsync_test",
    "spring.datasource.password=ci-test-password",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "jwt.secret=test-only-signing-key-0123456789-abcdef"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class PostgresPersistenceTest {
    @Autowired UserRepository users;
    @Autowired JdbcTemplate jdbc;

    @Test
    void verifiesRealPostgresAndPersistsUser() {
        assertTrue(jdbc.queryForObject("select version()", String.class).contains("PostgreSQL"));
        User saved = users.saveAndFlush(new User(null,"Test User","postgres@example.com","test-password",Role.DEVELOPER));
        assertNotNull(saved.getId());
        assertEquals(saved.getId(),users.findByEmail("postgres@example.com").orElseThrow().getId());
    }

    @Test
    void enforcesUniqueEmailInPostgres() {
        users.saveAndFlush(new User(null,"First","duplicate@example.com","test-password",Role.DEVELOPER));
        assertThrows(DataIntegrityViolationException.class, () ->
            users.saveAndFlush(new User(null,"Second","duplicate@example.com","test-password",Role.DEVELOPER)));
    }
}
