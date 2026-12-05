package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.repository;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.CheckoutSession;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.CheckoutSessionStatus;

import jakarta.persistence.LockModeType;

public interface CheckoutSessionRepository extends JpaRepository<CheckoutSession, UUID> {

	@EntityGraph(attributePaths = { "items", "items.product" })
	Optional<CheckoutSession> findByReferenceAndUser_Id(String reference, UUID userId);

	/**
	 * Bloquea la sesión para que dos cobros concurrentes no creen dos pedidos.
	 * Las líneas se cargan dentro de la misma transacción.
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select s from CheckoutSession s where s.reference = :reference and s.user.id = :userId")
	Optional<CheckoutSession> findByReferenceAndUserIdForUpdate(
			@Param("reference") String reference, @Param("userId") UUID userId);

	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("update CheckoutSession s set s.status = :expired, s.updatedAt = :updatedAt "
			+ "where s.status = :open and s.expiresAt < :now")
	int markExpired(@Param("open") CheckoutSessionStatus open,
			@Param("expired") CheckoutSessionStatus expired,
			@Param("now") Instant now,
			@Param("updatedAt") LocalDateTime updatedAt);

	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("delete from CheckoutSession s where s.createdAt < :cutoff")
	int deleteCreatedBefore(@Param("cutoff") LocalDateTime cutoff);
}
