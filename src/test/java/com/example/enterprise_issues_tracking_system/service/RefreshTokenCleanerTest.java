package com.example.enterprise_issues_tracking_system.service;

import com.example.enterprise_issues_tracking_system.repository.RefreshTokenRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RefreshTokenCleanerTest {

    @Mock
    private RefreshTokenRepository refreshTokenRepository;
    @InjectMocks
    private RefreshTokenCleaner cleaner;

    @Test
    void deleteExpiredTokens_shouldDeleteEverythingExpiredAsOfNow() {
        LocalDateTime before = LocalDateTime.now();
        when(refreshTokenRepository.deleteExpired(any(LocalDateTime.class))).thenReturn(3);

        cleaner.deleteExpiredTokens();

        ArgumentCaptor<LocalDateTime> captor = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(refreshTokenRepository).deleteExpired(captor.capture());
        assertFalse(captor.getValue().isBefore(before));
    }
}