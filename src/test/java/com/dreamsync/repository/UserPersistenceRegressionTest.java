package com.dreamsync.repository;

import com.dreamsync.entity.User;
import com.dreamsync.enums.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest(properties = {
    "spring.datasource.password=",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "jwt.secret=test-only-signing-key-0123456789-abcdef"
})
class UserPersistenceRegressionTest {
    @Autowired UserRepository users;

    private User user(String email) {
        return new User(null, "Test User", email, "test-password-hash", Role.DEVELOPER);
    }

    @Test
    void persistsAndFindsUserByEmail() {
        User saved = users.saveAndFlush(user("one@example.com"));
        assertNotNull(saved.getId());
        User found = users.findByEmail("one@example.com").orElseThrow();
        assertEquals(saved.getId(), found.getId());
        assertEquals(Role.DEVELOPER, found.getRole());
    }

    @Test
    void unknownEmailReturnsEmpty() {
        assertTrue(users.findByEmail("missing@example.com").isEmpty());
    }

    @Test
    void duplicateEmailViolatesDatabaseConstraint() {
        users.saveAndFlush(user("duplicate@example.com"));
        assertThrows(DataIntegrityViolationException.class,
                () -> users.saveAndFlush(user("duplicate@example.com")));
    }

    @Test
    void deletedUserCannotBeFound() {
        User saved = users.saveAndFlush(user("deleted@example.com"));
        users.delete(saved);
        users.flush();
        assertTrue(users.findByEmail("deleted@example.com").isEmpty());
    }
}
