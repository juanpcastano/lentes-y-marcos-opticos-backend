package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto;

import java.math.BigDecimal;
import java.util.UUID;

/** Snapshot de una línea de pedido. */
public record OrderItemDto(
		UUID id,
		String sku,
		String productName,
		String brand,
		String reference,
		String color,
		String imageUrl,
		BigDecimal unitPrice,
		Integer quantity,
		BigDecimal lineTotal) {
}
