package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.controller;

import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.OrderDetailDto;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.OrderSummaryDto;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.PageResponse;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.service.OrderService;

import lombok.AllArgsConstructor;

/** Consulta de pedidos del usuario autenticado. */
@RestController
@RequestMapping("/api/orders")
@AllArgsConstructor
public class OrderController {

	private final OrderService orderService;

	@GetMapping
	public ResponseEntity<PageResponse<OrderSummaryDto>> list(
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {
		return ResponseEntity.ok(orderService.listUserOrders(page, size));
	}

	@GetMapping("/{id}")
	public ResponseEntity<OrderDetailDto> detail(@PathVariable UUID id) {
		return ResponseEntity.ok(orderService.getUserOrder(id));
	}
}
