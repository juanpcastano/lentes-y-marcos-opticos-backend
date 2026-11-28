package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.service;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.DocumentTypeResponse;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.SoftixProfileResponse;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.SoftixProfileUpdateRequest;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.User;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.exception.ApiException;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.integration.softix.SoftixDtos.CustomerCreateRequest;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.integration.softix.SoftixDtos.CustomerResponse;

import lombok.AllArgsConstructor;

/**
 * Lectura y edición de la ficha de un usuario ya autenticado. La vinculación y
 * creación iniciales pertenecen a {@link RegistrationService}; aquí solo se
 * edita la lista blanca de datos personales.
 */
@Service
@AllArgsConstructor
public class SoftixProfileService {

	private final AuthService authService;
	private final SoftixCustomerGateway gateway;
	private final SoftixWriteLimiter writeLimiter;
	private final ProfileEditCooldown editCooldown;

	@Transactional(readOnly = true)
	public SoftixProfileResponse getProfile() {
		User user = requireLinked();
		SoftixProfileResponse profile = gateway
				.toProfile(gateway.fetchCustomer(user.getSoftixClientId()));
		return profile.withNextEditAllowedAt(editCooldown.nextEditAllowedAt(user));
	}

	@Transactional
	public SoftixProfileResponse updateProfile(SoftixProfileUpdateRequest request) {
		User user = requireLinked();
		User locked = editCooldown.lockAndCheck(user);
		writeLimiter.checkAndRecord(locked.getPhoneE164(),
				SoftixWriteLimiter.OPERATION_UPDATE);

		CustomerResponse current = gateway.fetchCustomer(locked.getSoftixClientId());
		CustomerCreateRequest body = gateway.merge(current, request, locked.getPhoneE164(),
				locked.getConsentAt() != null);

		gateway.updateCustomer(current.documentId(), body);
		editCooldown.markSuccess(locked);
		return gateway.toProfile(body)
				.withNextEditAllowedAt(editCooldown.nextEditAllowedAt(locked));
	}

	@Transactional(readOnly = true)
	public List<DocumentTypeResponse> documentTypes() {
		return gateway.documentTypes();
	}

	private User requireLinked() {
		User user = authService.currentUser();
		if (user.getSoftixClientId() == null) {
			throw new ApiException(HttpStatus.CONFLICT,
					"Tu cuenta todavía no está vinculada.");
		}
		return user;
	}
}
