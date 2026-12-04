package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto;

import java.util.UUID;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Línea enviada por el checkout: solo producto y cantidad; el precio lo pone el backend. */
public record CheckoutItemRequest(
		@NotNull UUID productId,
		@NotNull @Min(1) Integer quantity) {
}
