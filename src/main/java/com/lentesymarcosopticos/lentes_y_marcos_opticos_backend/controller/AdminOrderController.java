package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.controller;

import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.AdminOrderDetailDto;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.AdminOrderSummaryDto;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.PageResponse;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.OrderStatus;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.service.OrderService;

import lombok.AllArgsConstructor;

/** Consulta administrativa de pedidos (solo ADMIN). */
@RestController
@RequestMapping("/api/admin/orders")
@AllArgsConstructor
public class AdminOrderController {

	private final OrderService orderService;

	@GetMapping
	public ResponseEntity<PageResponse<AdminOrderSummaryDto>> list(
			@RequestParam(required = false) OrderStatus status,
			@RequestParam(required = false) String search,
			@RequestParam(required = false) String sort,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {
		return ResponseEntity.ok(orderService.listAdminOrders(status, search, sort, page, size));
	}

	@GetMapping("/{id}")
	public ResponseEntity<AdminOrderDetailDto> detail(@PathVariable UUID id) {
		return ResponseEntity.ok(orderService.getAdminOrder(id));
	}
}
