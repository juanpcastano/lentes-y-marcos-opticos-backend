package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Alta/edición de una ciudad desde el panel administrativo. */
public record CityRequest(
		@NotBlank @Size(max = 100) String name,
		@Size(max = 100) String department,
		Boolean active) {
}
