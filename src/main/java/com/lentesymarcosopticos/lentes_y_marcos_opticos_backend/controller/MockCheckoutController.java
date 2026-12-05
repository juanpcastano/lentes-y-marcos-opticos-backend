package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.controller;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.CheckoutResponse;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.service.CheckoutService;

import lombok.AllArgsConstructor;

/**
 * Pago simulado temporal. No sustituye la validación: solo completa una sesión
 * de checkout ya validada contra Softix. Se desactiva con
 * CHECKOUT_MOCK_PAYMENT_ENABLED=false y se retira cuando entre Wompi real.
 */
@RestController
@RequestMapping("/api/checkout")
@AllArgsConstructor
@ConditionalOnProperty(name = "checkout.mock-payment-enabled", havingValue = "true")
public class MockCheckoutController {

	private final CheckoutService checkoutService;

	@PostMapping("/sessions/{reference}/mock-pay")
	public ResponseEntity<CheckoutResponse> pay(@PathVariable String reference) {
		return ResponseEntity.status(201)
				.body(checkoutService.completeMockPayment(reference));
	}
}
