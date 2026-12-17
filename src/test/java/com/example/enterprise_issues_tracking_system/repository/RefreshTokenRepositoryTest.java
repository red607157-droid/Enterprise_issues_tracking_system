package com.example.enterprise_issues_tracking_system.repository;

import com.example.enterprise_issues_tracking_system.entity.RefreshToken;
import com.example.enterprise_issues_tracking_system.entity.User;
import com.example.enterprise_issues_tracking_system.entity.UserStatus;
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
import java.util.List;
import java.util.TimeZone;

import static org.junit.jupiter.api.Assertions.*;

@ImportAutoConfiguration(FlywayAutoConfiguration.class)
@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
class RefreshTokenRepositoryTest {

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

    @Autowired RefreshTokenRepository refreshTokenRepository;
    @Autowired
    UserRepository userRepository;

    @Test
    void deleteExpired_shouldRemoveOnlyExpiredTokens() {
        User user = userRepository.save(User.builder()
                .email("a@x.com").password("x").fullName("Ana")
                .userStatus(UserStatus.ACTIVE).build());
        refreshTokenRepository.save(RefreshToken.builder()
                .refreshToken("old").expiredAt(LocalDateTime.now().minusDays(1)).user(user).build());
        refreshTokenRepository.save(RefreshToken.builder()
                .refreshToken("fresh").expiredAt(LocalDateTime.now().plusDays(1)).user(user).build());
        refreshTokenRepository.flush();

        int deleted = refreshTokenRepository.deleteExpired(LocalDateTime.now());

        assertEquals(1, deleted);
        assertEquals(List.of("fresh"),
                refreshTokenRepository.findAll().stream().map(RefreshToken::getRefreshToken).toList());
    }

}