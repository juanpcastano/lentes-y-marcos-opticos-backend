package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.DeliveryMethod;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.OrderStatus;

/** Detalle completo del pedido para el cliente. */
public record OrderDetailDto(
		UUID id,
		String orderNumber,
		OrderStatus status,
		DeliveryMethod deliveryMethod,
		String recipientName,
		String contactPhone,
		OrderAddressDto address,
		BigDecimal subtotal,
		BigDecimal shippingCost,
		BigDecimal total,
		String currency,
		LocalDateTime paidAt,
		LocalDateTime createdAt,
		List<OrderItemDto> items) {
}
