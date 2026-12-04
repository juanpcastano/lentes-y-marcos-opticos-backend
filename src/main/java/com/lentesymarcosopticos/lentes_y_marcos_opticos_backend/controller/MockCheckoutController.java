package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.controller;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.CheckoutRequest;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.CheckoutResponse;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.service.OrderService;

import jakarta.validation.Valid;
import lombok.AllArgsConstructor;

/**
 * Checkout temporal con Wompi simulado. Se desactiva con
 * CHECKOUT_MOCK_PAYMENT_ENABLED=false y se elimina cuando entre el pago real.
 */
@RestController
@RequestMapping("/api/checkout")
@AllArgsConstructor
@ConditionalOnProperty(name = "checkout.mock-payment-enabled", havingValue = "true")
public class MockCheckoutController {

	private final OrderService orderService;

	@PostMapping("/mock-pay")
	public ResponseEntity<CheckoutResponse> pay(@Valid @RequestBody CheckoutRequest request) {
		return ResponseEntity.status(201).body(orderService.createMockPaidOrder(request));
	}
}
