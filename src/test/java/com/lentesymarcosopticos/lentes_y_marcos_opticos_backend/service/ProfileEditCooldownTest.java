package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.User;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.exception.ApiException;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class ProfileEditCooldownTest {

	@Mock
	private UserRepository userRepository;

	@Test
	void permiteLaPrimeraEdicionSinHistorial() {
		User user = user(null);
		when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
		when(userRepository.lockLastProfileEditAt(user.getId())).thenReturn(null);

		User locked = cooldown(7).lockAndCheck(user);

		assertThat(locked).isSameAs(user);
		verify(userRepository).lockLastProfileEditAt(user.getId());
	}

	@Test
	void bloqueaUnaEdicionDentroDelCooldown() {
		User user = user(null);
		when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
		when(userRepository.lockLastProfileEditAt(user.getId()))
				.thenReturn(LocalDateTime.now().minusDays(2));

		assertThatThrownBy(() -> cooldown(7).lockAndCheck(user))
				.isInstanceOfSatisfying(ApiException.class, ex -> {
					assertThat(ex.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
					assertThat(ex.getMessage()).contains("Podrás editar de nuevo el");
				});
	}

	@Test
	void permiteEditarCuandoYaPasoElCooldown() {
		User user = user(null);
		when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
		when(userRepository.lockLastProfileEditAt(user.getId()))
				.thenReturn(LocalDateTime.now().minusDays(8));

		assertThat(cooldown(7).lockAndCheck(user)).isSameAs(user);
	}

	@Test
	void marcaElCambioExitosoYExponeLaProximaFecha() {
		User user = user(null);
		ProfileEditCooldown cooldown = cooldown(7);

		cooldown.markSuccess(user);

		assertThat(user.getLastProfileEditAt()).isNotNull();
		assertThat(cooldown.nextEditAllowedAt(user))
				.isAfter(LocalDateTime.now().plusDays(6));
	}

	@Test
	void noExponeFechaCuandoElCooldownYaPaso() {
		User user = user(LocalDateTime.now().minusDays(8));

		assertThat(cooldown(7).nextEditAllowedAt(user)).isNull();
	}

	private ProfileEditCooldown cooldown(int days) {
		return new ProfileEditCooldown(userRepository, days);
	}

	private User user(LocalDateTime lastEditAt) {
		User user = new User();
		user.setId(UUID.randomUUID());
		user.setPhoneE164("+573001234567");
		user.setLastProfileEditAt(lastEditAt);
		return user;
	}
}
