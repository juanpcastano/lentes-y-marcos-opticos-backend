package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto;

import java.util.UUID;

/** Ciudad de entrega administrable. */
public record CityDto(
		UUID id,
		String name,
		String department,
		boolean active,
		boolean isDefault) {
}
