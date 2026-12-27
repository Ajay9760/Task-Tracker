package com.Assignment.Task_Tracker.Repository;

import com.Assignment.Task_Tracker.Entity.Task;
import com.Assignment.Task_Tracker.Entity.Team;
import com.Assignment.Task_Tracker.Entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DataJpaTest
class TaskRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private TaskRepository taskRepository;

    private User alice;
    private User bob;

    @BeforeEach
    void seed() {
        alice = persistUser("alice");
        bob = persistUser("bob");

        Team aliceTeam = persistTeam("alice-team", alice);
        Team bobTeam = persistTeam("bob-team", bob);

        persistTask("Fix login bug", "auth module", Task.TaskStatus.OPEN, aliceTeam, alice);
        persistTask("Write docs", "readme and wiki", Task.TaskStatus.DONE, aliceTeam, alice);
        persistTask("Deploy service", "ci pipeline", Task.TaskStatus.OPEN, aliceTeam, alice);
        persistTask("Bob's private task", "login related", Task.TaskStatus.OPEN, bobTeam, bob);
        em.flush();
        em.clear();
    }

    private User persistUser(String name) {
        return em.persist(User.builder().username(name).email(name + "@example.com")
                .password("x").firstName(name).lastName("User").build());
    }

    private Team persistTeam(String name, User owner) {
        Team team = Team.builder().name(name).createdBy(owner).build();
        team.getMembers().add(owner);
        return em.persist(team);
    }

    private void persistTask(String title, String description, Task.TaskStatus status, Team team, User creator) {
        em.persist(Task.builder().title(title).description(description).status(status)
                .team(team).createdBy(creator).build());
    }

    @Test
    void findVisible_returnsOnlyTasksFromTheUsersTeams() {
        Page<Task> page = taskRepository.findVisible(alice.getId(), PageRequest.of(0, 10));

        assertEquals(3, page.getTotalElements());
        page.getContent().forEach(t -> assertEquals("alice-team", t.getTeam().getName()));
    }

    @Test
    void findVisible_paginatesResults() {
        Page<Task> first = taskRepository.findVisible(alice.getId(), PageRequest.of(0, 2));

        assertEquals(2, first.getContent().size());
        assertEquals(3, first.getTotalElements());
        assertEquals(2, first.getTotalPages());
        assertEquals(1, taskRepository.findVisible(alice.getId(), PageRequest.of(1, 2)).getContent().size());
    }

    @Test
    void findVisibleByStatus_filtersByStatus() {
        Page<Task> done = taskRepository.findVisibleByStatus(alice.getId(), Task.TaskStatus.DONE, PageRequest.of(0, 10));

        assertEquals(1, done.getTotalElements());
        assertEquals("Write docs", done.getContent().get(0).getTitle());
    }

    @Test
    void searchVisible_matchesTitleOrDescriptionCaseInsensitively() {
        assertEquals(1, taskRepository.searchVisible(alice.getId(), "LOGIN", PageRequest.of(0, 10)).getTotalElements());
        assertEquals(1, taskRepository.searchVisible(alice.getId(), "wiki", PageRequest.of(0, 10)).getTotalElements());
    }

    @Test
    void searchVisible_doesNotLeakTasksFromOtherTeams() {
        Page<Task> page = taskRepository.searchVisible(alice.getId(), "private", PageRequest.of(0, 10));

        assertEquals(0, page.getTotalElements());
    }

    @Test
    void searchVisibleByStatus_combinesSearchAndStatus() {
        assertEquals(1, taskRepository.searchVisibleByStatus(
                alice.getId(), "deploy", Task.TaskStatus.OPEN, PageRequest.of(0, 10)).getTotalElements());
        assertEquals(0, taskRepository.searchVisibleByStatus(
                alice.getId(), "deploy", Task.TaskStatus.DONE, PageRequest.of(0, 10)).getTotalElements());
    }
}
