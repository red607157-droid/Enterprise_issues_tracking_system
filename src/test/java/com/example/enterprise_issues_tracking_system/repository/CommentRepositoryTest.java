package com.example.enterprise_issues_tracking_system.repository;

import com.example.enterprise_issues_tracking_system.entity.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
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
class CommentRepositoryTest {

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
    CommentRepository commentRepository;
    @Autowired IssueRepository issueRepository;
    @Autowired ProjectRepository projectRepository;
    @Autowired UserRepository userRepository;

    private User author;
    private Issue issue;

    @BeforeEach
    void setUp() {
        author = userRepository.save(User.builder()
                .email("a@x.com").password("x").fullName("Ana")
                .userStatus(UserStatus.ACTIVE).build());
        Project project = projectRepository.save(Project.builder()
                .key("AAA").name("Proj").owner(author).build());
        issue = newIssue(project);
    }

    private Issue newIssue(Project project) {
        return issueRepository.save(Issue.builder()
                .title("t").type("BUG").dueDate(LocalDateTime.now().plusDays(1))
                .issuePriority(IssuePriority.LOW).issueStatus(IssueStatus.OPEN)
                .project(project).reporter(author).build());
    }

    private Comment saveComment(Issue onIssue, String body, Comment parent) {
        return commentRepository.save(Comment.builder()
                .body(body).createdAt(LocalDateTime.now())
                .issue(onIssue).author(author).parentComment(parent).build());
    }

    private Comment softDelete(Comment comment) {
        comment.softDelete();
        return commentRepository.saveAndFlush(comment);
    }

    private Set<String> bodies(Page<Comment> page) {
        return page.getContent().stream().map(Comment::getBody).collect(Collectors.toSet());
    }

    @Test
    void findByIdAndDeletedAtIsNull_shouldHideDeletedComments() {
        Comment live = saveComment(issue, "live", null);
        Comment gone = softDelete(saveComment(issue, "gone", null));

        assertTrue(commentRepository.findByIdAndDeletedAtIsNull(live.getId()).isPresent());
        assertTrue(commentRepository.findByIdAndDeletedAtIsNull(gone.getId()).isEmpty());
    }

    @Test
    void findVisibleByIssueId_shouldListLiveCommentsAndHideDeletedOnesWithoutReplies() {
        saveComment(issue, "live", null);
        softDelete(saveComment(issue, "deleted, no replies", null));

        Page<Comment> page = commentRepository.findVisibleByIssueId(issue.getId(), Pageable.unpaged());

        assertEquals(Set.of("live"), bodies(page));
    }

    @Test
    void findVisibleByIssueId_shouldKeepADeletedCommentThatHasReplies() {
        Comment parent = saveComment(issue, "deleted parent", null);
        saveComment(issue, "reply", parent);
        softDelete(parent);

        Page<Comment> page = commentRepository.findVisibleByIssueId(issue.getId(), Pageable.unpaged());

        assertEquals(Set.of("deleted parent", "reply"), bodies(page));
    }

    @Test
    void findVisibleByIssueId_shouldOnlyReturnCommentsOfThatIssue() {
        Issue other = newIssue(issue.getProject());
        saveComment(issue, "mine", null);
        saveComment(other, "theirs", null);

        Page<Comment> page = commentRepository.findVisibleByIssueId(issue.getId(), Pageable.unpaged());

        assertEquals(Set.of("mine"), bodies(page));
    }
}