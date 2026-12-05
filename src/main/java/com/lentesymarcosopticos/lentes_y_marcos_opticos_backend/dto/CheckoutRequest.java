package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto;

import java.util.List;
import java.util.UUID;

import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.DeliveryMethod;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Solicitud para crear una sesión de checkout validada antes del pago. El
 * cliente solo envía producto y cantidad; el backend resuelve SKU, precio y
 * disponibilidad contra Softix.
 */
public record CheckoutRequest(
		@NotEmpty @Size(max = 50) List<@Valid CheckoutItemRequest> items,
		@NotNull DeliveryMethod deliveryMethod,
		UUID addressId) {
}
