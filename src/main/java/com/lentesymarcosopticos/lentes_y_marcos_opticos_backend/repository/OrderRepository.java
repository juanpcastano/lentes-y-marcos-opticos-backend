package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.Order;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.OrderStatus;

public interface OrderRepository extends JpaRepository<Order, UUID> {

	Page<Order> findByUser_Id(UUID userId, Pageable pageable);

	Page<Order> findByStatus(OrderStatus status, Pageable pageable);

	Page<Order> findByOrderNumberContainingIgnoreCase(String orderNumber, Pageable pageable);

	Page<Order> findByStatusAndOrderNumberContainingIgnoreCase(OrderStatus status,
			String orderNumber, Pageable pageable);

	@Query("""
			SELECT DISTINCT o FROM Order o
			LEFT JOIN FETCH o.items
			WHERE o.id = :id AND o.user.id = :userId
			""")
	Optional<Order> findDetailByIdAndUserId(@Param("id") UUID id,
			@Param("userId") UUID userId);

	@Query("""
			SELECT DISTINCT o FROM Order o
			LEFT JOIN FETCH o.items
			WHERE o.id = :id
			""")
	Optional<Order> findDetailById(@Param("id") UUID id);

	@Query(value = "SELECT nextval('order_number_seq')", nativeQuery = true)
	Long nextOrderNumber();
}
