package com.example.enterprise_issues_tracking_system.repository;

import com.example.enterprise_issues_tracking_system.entity.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.time.LocalDateTime;
import java.util.TimeZone;

import static org.junit.jupiter.api.Assertions.*;

@ImportAutoConfiguration(FlywayAutoConfiguration.class)
@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
class AttachmentRepositoryTest {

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
    AttachmentRepository attachmentRepository;
    @Autowired IssueRepository issueRepository;
    @Autowired ProjectRepository projectRepository;
    @Autowired UserRepository userRepository;

    @Test
    void save_shouldSetCreatedAtAutomatically() {
        User user = userRepository.save(User.builder()
                .email("a@x.com").password("x").fullName("Ana")
                .userStatus(UserStatus.ACTIVE).build());
        Project project = projectRepository.save(Project.builder()
                .key("AAA").name("Proj").owner(user).build());
        Issue issue = issueRepository.save(Issue.builder()
                .title("t").type("BUG").dueDate(LocalDateTime.now().plusDays(1))
                .issuePriority(IssuePriority.LOW).issueStatus(IssueStatus.OPEN)
                .project(project).reporter(user).build());

        Attachment saved = attachmentRepository.saveAndFlush(Attachment.builder()
                .originalFilename("a.txt").storageKey("issues/1/attachments/k-a.txt")
                .contentType("text/plain").fileSize(1L).issue(issue).uploadedBy(user).build());

        assertNotNull(saved.getCreatedAt());
    }

}