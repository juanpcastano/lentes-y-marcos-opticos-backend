package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity;

/** Estado de una sesión de checkout antes de que exista el pedido. */
public enum CheckoutSessionStatus {
	OPEN,
	COMPLETED,
	EXPIRED,
	CANCELLED
}
