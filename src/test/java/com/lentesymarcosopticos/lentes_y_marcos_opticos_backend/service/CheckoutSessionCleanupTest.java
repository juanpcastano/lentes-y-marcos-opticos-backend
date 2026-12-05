package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.CheckoutSessionStatus;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.repository.CheckoutSessionRepository;

@ExtendWith(MockitoExtension.class)
class CheckoutSessionCleanupTest {

	@Mock
	private CheckoutSessionRepository sessionRepository;

	@Test
	void marksExpiredSessionsAndDeletesOldOnes() {
		CheckoutSettings settings = new CheckoutSettings(15, 7, BigDecimal.ZERO, true);
		CheckoutSessionCleanup cleanup = new CheckoutSessionCleanup(sessionRepository, settings);
		when(sessionRepository.markExpired(eq(CheckoutSessionStatus.OPEN),
				eq(CheckoutSessionStatus.EXPIRED), any(Instant.class), any(LocalDateTime.class)))
				.thenReturn(2);
		when(sessionRepository.deleteCreatedBefore(any(LocalDateTime.class))).thenReturn(3);

		cleanup.cleanup();

		verify(sessionRepository).markExpired(eq(CheckoutSessionStatus.OPEN),
				eq(CheckoutSessionStatus.EXPIRED), any(Instant.class), any(LocalDateTime.class));
		verify(sessionRepository).deleteCreatedBefore(any(LocalDateTime.class));
	}
}
