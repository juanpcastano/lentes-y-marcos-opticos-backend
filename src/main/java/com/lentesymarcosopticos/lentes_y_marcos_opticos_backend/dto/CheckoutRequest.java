package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto;

import java.util.List;
import java.util.UUID;

import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.DeliveryMethod;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Checkout simulado de la Fase 3. En Fase 4/5 este DTO se reemplaza por la
 * creación de la referencia Wompi y el pedido nace en el webhook.
 */
public record CheckoutRequest(
		@NotEmpty @Size(max = 50) List<@Valid CheckoutItemRequest> items,
		@NotNull DeliveryMethod deliveryMethod,
		UUID addressId) {
}
