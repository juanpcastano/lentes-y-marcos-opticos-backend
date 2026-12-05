package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.CheckoutRequest;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.CheckoutSessionResponse;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.service.CheckoutService;

import jakarta.validation.Valid;
import lombok.AllArgsConstructor;

/** Checkout validado antes de iniciar el pago. */
@RestController
@RequestMapping("/api/checkout")
@AllArgsConstructor
public class CheckoutController {

	private final CheckoutService checkoutService;

	@PostMapping("/sessions")
	public ResponseEntity<CheckoutSessionResponse> create(
			@Valid @RequestBody CheckoutRequest request) {
		return ResponseEntity.status(201).body(checkoutService.createSession(request));
	}

	@GetMapping("/sessions/{reference}")
	public ResponseEntity<CheckoutSessionResponse> get(@PathVariable String reference) {
		return ResponseEntity.ok(checkoutService.getSession(reference));
	}

	@PostMapping("/sessions/{reference}/validate")
	public ResponseEntity<CheckoutSessionResponse> validate(@PathVariable String reference) {
		return ResponseEntity.ok(checkoutService.validateSession(reference));
	}

	@PostMapping("/sessions/{reference}/cancel")
	public ResponseEntity<Void> cancel(@PathVariable String reference) {
		checkoutService.cancelSession(reference);
		return ResponseEntity.noContent().build();
	}
}
