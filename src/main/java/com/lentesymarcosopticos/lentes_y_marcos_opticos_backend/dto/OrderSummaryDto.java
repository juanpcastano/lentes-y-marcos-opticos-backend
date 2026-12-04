package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.DeliveryMethod;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.OrderStatus;

/** Resumen de pedido para la cuenta del cliente. */
public record OrderSummaryDto(
		UUID id,
		String orderNumber,
		OrderStatus status,
		DeliveryMethod deliveryMethod,
		BigDecimal total,
		String currency,
		LocalDateTime createdAt,
		int itemCount) {
}
