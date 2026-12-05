package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.service;

import java.time.Instant;
import java.time.LocalDateTime;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.CheckoutSessionStatus;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.repository.CheckoutSessionRepository;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** Marca sesiones vencidas y borra las antiguas; el pedido conserva su historia. */
@Service
@Slf4j
@AllArgsConstructor
public class CheckoutSessionCleanup {

	private final CheckoutSessionRepository sessionRepository;
	private final CheckoutSettings settings;

	@Scheduled(cron = "${checkout.session-cleanup-cron:0 */10 * * * *}")
	@Transactional
	public void cleanup() {
		int expired = sessionRepository.markExpired(CheckoutSessionStatus.OPEN,
				CheckoutSessionStatus.EXPIRED, Instant.now(), LocalDateTime.now());
		int deleted = sessionRepository.deleteCreatedBefore(
				LocalDateTime.now().minusDays(settings.getSessionRetentionDays()));
		if (expired > 0 || deleted > 0) {
			log.info("Checkout: {} sesiones expiradas, {} sesiones antiguas eliminadas",
					expired, deleted);
		}
	}
}
