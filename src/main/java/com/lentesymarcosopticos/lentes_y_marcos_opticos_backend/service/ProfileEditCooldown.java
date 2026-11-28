package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.User;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.exception.ApiException;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.repository.UserRepository;

/**
 * Cooldown de edición del perfil. Solo se activa después de una escritura
 * exitosa en Softix; los intentos fallidos no bloquean al usuario. La fila del
 * usuario se bloquea durante toda la operación para que dos solicitudes
 * simultáneas no puedan editar dos veces.
 */
@Service
public class ProfileEditCooldown {

	private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter
			.ofPattern("d 'de' MMMM 'de' yyyy", Locale.forLanguageTag("es-CO"));

	private final UserRepository userRepository;
	private final int cooldownDays;

	public ProfileEditCooldown(UserRepository userRepository,
			@Value("${softix.profile-edit.cooldown-days:7}") int cooldownDays) {
		this.userRepository = userRepository;
		this.cooldownDays = cooldownDays;
	}

	public User lockAndCheck(User user) {
		User locked = userRepository.findById(user.getId())
				.orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED,
						"Sesión no válida."));
		LocalDateTime lastEditAt = userRepository.lockLastProfileEditAt(locked.getId());
		locked.setLastProfileEditAt(lastEditAt);

		LocalDateTime next = nextEditAllowedAt(lastEditAt);
		if (next != null) {
			throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,
					"Ya actualizaste tus datos recientemente. Podrás editar de nuevo el "
							+ DATE_FORMAT.format(next) + ".");
		}
		return locked;
	}

	public void markSuccess(User user) {
		user.setLastProfileEditAt(LocalDateTime.now().withNano(0));
	}

	public LocalDateTime nextEditAllowedAt(User user) {
		return nextEditAllowedAt(user.getLastProfileEditAt());
	}

	LocalDateTime nextEditAllowedAt(LocalDateTime lastEditAt) {
		if (lastEditAt == null || cooldownDays <= 0) {
			return null;
		}
		LocalDateTime next = lastEditAt.plusDays(cooldownDays);
		return next.isAfter(LocalDateTime.now()) ? next : null;
	}
}
