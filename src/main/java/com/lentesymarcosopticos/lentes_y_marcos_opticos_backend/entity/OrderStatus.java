package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity;

/**
 * Estados del pedido. El pedido nace en PAID porque solo se crea después de
 * confirmar el pago. La transición ready_for_pickup aplica a recogida y
 * shipping a domicilio; las transiciones se validan en la administración.
 */
public enum OrderStatus {
	PAID,
	PREPARING,
	SHIPPING,
	READY_FOR_PICKUP,
	DELIVERED,
	INVOICED
}
