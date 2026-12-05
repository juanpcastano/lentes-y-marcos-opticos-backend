package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.CheckoutSessionStatus;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.DeliveryMethod;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.PaymentProvider;

/** Resultado de validar el carrito antes de iniciar el pago. */
public record CheckoutSessionResponse(
		String reference,
		CheckoutSessionStatus status,
		Instant expiresAt,
		DeliveryMethod deliveryMethod,
		OrderAddressDto address,
		List<CheckoutSessionItemDto> items,
		BigDecimal subtotal,
		BigDecimal shippingCost,
		BigDecimal total,
		BigDecimal previousTotal,
		long amountInCents,
		String currency,
		boolean priceChanged,
		boolean quantityAdjusted,
		List<CheckoutWarningDto> warnings,
		PaymentProvider paymentMode,
		UUID orderId,
		String orderNumber) {
}
