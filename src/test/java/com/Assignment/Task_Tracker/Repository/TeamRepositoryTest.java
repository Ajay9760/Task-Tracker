package com.Assignment.Task_Tracker.Repository;

import com.Assignment.Task_Tracker.Entity.Team;
import com.Assignment.Task_Tracker.Entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
class TeamRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private TeamRepository teamRepository;

    @Test
    void existsByName_andFindByName_workForStoredTeams() {
        User owner = em.persist(User.builder().username("owner").email("owner@example.com")
                .password("x").firstName("O").lastName("W").build());
        em.persistAndFlush(Team.builder().name("Platform").createdBy(owner).build());

        assertTrue(teamRepository.existsByName("Platform"));
        assertFalse(teamRepository.existsByName("Missing"));
        assertEquals("Platform", teamRepository.findByName("Platform").orElseThrow().getName());
    }
}
