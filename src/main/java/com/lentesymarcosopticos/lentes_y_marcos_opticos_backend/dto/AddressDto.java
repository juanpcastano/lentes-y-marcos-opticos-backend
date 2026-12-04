package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto;

import java.util.UUID;

/** Dirección del usuario autenticado. */
public record AddressDto(
		UUID id,
		String label,
		String street,
		String details,
		boolean isDefault,
		UUID cityId,
		String cityName,
		String cityDepartment,
		boolean cityActive) {
}
