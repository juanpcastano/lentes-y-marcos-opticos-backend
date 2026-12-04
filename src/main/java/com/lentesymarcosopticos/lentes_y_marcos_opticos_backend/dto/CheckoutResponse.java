package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto;

import java.math.BigDecimal;
import java.util.UUID;

import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.OrderStatus;

/** Resultado de un checkout confirmado. */
public record CheckoutResponse(
		UUID orderId,
		String orderNumber,
		OrderStatus status,
		BigDecimal total,
		String currency) {
}
