package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto;

import java.math.BigDecimal;
import java.util.UUID;

/** Línea de una sesión de checkout ya validada contra Softix. */
public record CheckoutSessionItemDto(
		UUID id,
		UUID productId,
		String sku,
		String name,
		String brand,
		String reference,
		String color,
		String imageUrl,
		BigDecimal unitPrice,
		BigDecimal previousUnitPrice,
		int quantity,
		int requestedQuantity,
		int availableQuantity,
		BigDecimal lineTotal) {
}
