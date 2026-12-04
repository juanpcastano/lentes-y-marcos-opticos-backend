package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto;

/** Snapshot de la dirección de entrega. Para recogida todos los campos son null. */
public record OrderAddressDto(
		String label,
		String street,
		String details,
		String city) {
}
