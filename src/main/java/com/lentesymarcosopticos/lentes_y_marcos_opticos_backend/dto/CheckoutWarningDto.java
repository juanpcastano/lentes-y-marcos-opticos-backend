package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto;

import java.util.UUID;

/** Cambio de precio o cantidad que el cliente debe revisar antes de pagar. */
public record CheckoutWarningDto(
		CheckoutWarningCode code,
		String message,
		UUID productId,
		String sku) {
}
