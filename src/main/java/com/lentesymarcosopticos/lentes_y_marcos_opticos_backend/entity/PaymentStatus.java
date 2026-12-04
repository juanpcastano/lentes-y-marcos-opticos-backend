package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity;

/** Estados de pago alineados con Wompi. */
public enum PaymentStatus {
	PENDING,
	APPROVED,
	DECLINED,
	VOIDED,
	ERROR
}
