package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Alta/edición de una dirección local. */
public record AddressRequest(
		@NotBlank @Size(max = 60) String label,
		@NotBlank @Size(max = 255) String street,
		@Size(max = 255) String details,
		@NotNull UUID cityId,
		Boolean isDefault) {
}
