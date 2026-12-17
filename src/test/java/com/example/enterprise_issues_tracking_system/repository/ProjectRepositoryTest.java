package com.example.enterprise_issues_tracking_system.repository;

import com.example.enterprise_issues_tracking_system.entity.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.TimeZone;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

@ImportAutoConfiguration(FlywayAutoConfiguration.class)
@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
class ProjectRepositoryTest {

    static {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
    }

    @Container
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18");

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired
    ProjectRepository projectRepository;
    @Autowired ProjectMemberRepository projectMemberRepository;
    @Autowired UserRepository userRepository;

    private User saveUser(String email) {
        return userRepository.save(User.builder()
                .email(email).password("x").fullName(email)
                .userStatus(UserStatus.ACTIVE).build());
    }

    private Project saveProject(User owner, String key) {
        projectRepository.flush();
        return projectRepository.save(Project.builder().key(key).name("Proj " + key).owner(owner).build());
    }

    private void addMember(Project project, User user, Role role) {
        ProjectMemberId id = new ProjectMemberId();
        id.setProject(project);
        id.setUser(user);
        ProjectMember member = new ProjectMember();
        member.setId(id);
        member.setRole(role);
        member.setCreatedAt(LocalDateTime.now());
        projectMemberRepository.save(member);
    }

    @Test
    void findVisibleById_whenCallerIsMember_shouldReturnTheProject() {
        User owner = saveUser("o@x.com");
        Project project = saveProject(owner, "AAA");
        addMember(project, owner, Role.ADMIN);

        assertTrue(projectRepository.findVisibleById(project.getId(), owner.getId()).isPresent());
    }

    @Test
    void findVisibleById_whenCallerIsNotMember_shouldReturnEmpty() {
        User owner = saveUser("o@x.com");
        User stranger = saveUser("s@x.com");
        Project project = saveProject(owner, "AAA");
        addMember(project, owner, Role.ADMIN);

        assertTrue(projectRepository.findVisibleById(project.getId(), stranger.getId()).isEmpty());
    }

    @Test
    void findVisibleById_whenProjectIsSoftDeleted_shouldReturnEmpty() {
        User owner = saveUser("o@x.com");
        Project project = saveProject(owner, "AAA");
        addMember(project, owner, Role.ADMIN);
        project.softDelete();
        projectRepository.saveAndFlush(project);

        assertTrue(projectRepository.findVisibleById(project.getId(), owner.getId()).isEmpty());
    }

    @Test
    void findAllVisible_shouldReturnOnlyTheCallersActiveProjects() {
        User ana = saveUser("a@x.com");
        User bao = saveUser("b@x.com");
        Project mine = saveProject(ana, "AAA");
        Project shared = saveProject(bao, "BBB");
        Project notMine = saveProject(bao, "CCC");
        Project deleted = saveProject(ana, "DDD");
        addMember(mine, ana, Role.ADMIN);
        addMember(shared, bao, Role.ADMIN);
        addMember(shared, ana, Role.DEVELOPER);
        addMember(notMine, bao, Role.ADMIN);
        addMember(deleted, ana, Role.ADMIN);
        deleted.softDelete();
        projectRepository.saveAndFlush(deleted);

        Page<Project> page = projectRepository.findAllVisible(ana.getId(), Pageable.unpaged());

        assertEquals(Set.of("AAA", "BBB"),
                page.getContent().stream().map(Project::getKey).collect(Collectors.toSet()));
    }

    @Test
    void existsByKey_shouldIgnoreSoftDeletedProjects() {
        User owner = saveUser("o@x.com");
        Project project = saveProject(owner, "AAA");
        assertTrue(projectRepository.existsByKeyAndDeletedAtIsNull("AAA"));

        project.softDelete();
        projectRepository.saveAndFlush(project);

        assertFalse(projectRepository.existsByKeyAndDeletedAtIsNull("AAA"));
    }

    @Test
    void existsByKeyAndIdNot_shouldExcludeTheProjectItself() {
        User owner = saveUser("o@x.com");
        Project project = saveProject(owner, "AAA");

        assertFalse(projectRepository.existsByKeyAndDeletedAtIsNullAndIdNot("AAA", project.getId()));
        assertTrue(projectRepository.existsByKeyAndDeletedAtIsNullAndIdNot("AAA", project.getId() + 1000));
    }

    @Test
    void projectKey_whenDuplicateAmongActiveProjects_shouldBeRejectedByTheDatabase() {
        User owner = saveUser("o@x.com");
        saveProject(owner, "AAA");

        assertThrows(DataIntegrityViolationException.class, () -> saveProject(owner, "AAA"));
    }

    @Test
    void projectKey_whenReusedAfterSoftDelete_shouldBeAllowed() {
        User owner = saveUser("o@x.com");
        Project first = saveProject(owner, "AAA");
        first.softDelete();
        projectRepository.saveAndFlush(first);

        assertDoesNotThrow(() -> saveProject(owner, "AAA"));
    }
}