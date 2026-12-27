package com.Assignment.Task_Tracker.Repository;

import com.Assignment.Task_Tracker.Entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
class UserRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private UserRepository userRepository;

    private void persistUser() {
        em.persistAndFlush(User.builder().username("ajay").email("ajay@example.com")
                .password("x").firstName("Ajay").lastName("Adire").build());
    }

    @Test
    void findByEmail_returnsUser() {
        persistUser();

        assertTrue(userRepository.findByEmail("ajay@example.com").isPresent());
        assertTrue(userRepository.findByEmail("other@example.com").isEmpty());
    }

    @Test
    void existsByEmailAndUsername_reflectStoredUsers() {
        persistUser();

        assertTrue(userRepository.existsByEmail("ajay@example.com"));
        assertTrue(userRepository.existsByUsername("ajay"));
        assertFalse(userRepository.existsByEmail("nobody@example.com"));
        assertFalse(userRepository.existsByUsername("nobody"));
    }
}
