package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.DeliveryMethod;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.OrderStatus;

/** Resumen de pedido para el panel administrativo. */
public record AdminOrderSummaryDto(
		UUID id,
		String orderNumber,
		String customerPhone,
		OrderStatus status,
		DeliveryMethod deliveryMethod,
		BigDecimal total,
		String currency,
		LocalDateTime createdAt,
		int itemCount) {
}
