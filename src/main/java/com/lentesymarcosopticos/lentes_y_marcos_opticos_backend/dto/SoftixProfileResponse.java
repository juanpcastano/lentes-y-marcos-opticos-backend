package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Datos personales de la ficha que el usuario puede ver y editar. */
public record SoftixProfileResponse(
		String documentType,
		String maskedDocumentId,
		String firstName,
		String middleName,
		String lastName,
		String secondLastName,
		String email,
		LocalDate birthDate,
		String gender,
		String city,
		String locality,
		String postalCode,
		String maritalStatus,
		String occupation,
		LocalDateTime nextEditAllowedAt) {

	public SoftixProfileResponse(String documentType, String maskedDocumentId,
			String firstName, String middleName, String lastName, String secondLastName,
			String email, LocalDate birthDate, String gender, String city, String locality,
			String postalCode, String maritalStatus, String occupation) {
		this(documentType, maskedDocumentId, firstName, middleName, lastName,
				secondLastName, email, birthDate, gender, city, locality, postalCode,
				maritalStatus, occupation, null);
	}

	public SoftixProfileResponse withNextEditAllowedAt(LocalDateTime next) {
		return new SoftixProfileResponse(documentType, maskedDocumentId, firstName,
				middleName, lastName, secondLastName, email, birthDate, gender, city,
				locality, postalCode, maritalStatus, occupation, next);
	}
}
