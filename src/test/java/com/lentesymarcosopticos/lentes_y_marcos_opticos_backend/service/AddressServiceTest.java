package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.AddressDto;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.AddressRequest;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.Address;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.City;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.User;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.exception.ApiException;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.repository.AddressRepository;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.repository.CityRepository;

@ExtendWith(MockitoExtension.class)
class AddressServiceTest {

	@Mock
	private AddressRepository addressRepository;
	@Mock
	private CityRepository cityRepository;
	@Mock
	private AuthService authService;

	private AddressService service;
	private User user;
	private City city;

	@BeforeEach
	void setUp() {
		service = new AddressService(addressRepository, cityRepository, authService);
		user = new User();
		user.setId(UUID.randomUUID());
		user.setPhoneE164("+573001234567");
		city = new City();
		city.setId(UUID.randomUUID());
		city.setName("Cali");
		city.setDepartment("Valle del Cauca");
		city.setIsActive(true);
		when(authService.currentUser()).thenReturn(user);
		lenient().when(cityRepository.findById(city.getId())).thenReturn(Optional.of(city));
		lenient().when(addressRepository.save(any(Address.class))).thenAnswer(invocation -> {
			Address address = invocation.getArgument(0);
			address.setId(UUID.randomUUID());
			return address;
		});
	}

	@Test
	void firstAddressBecomesDefault() {
		when(addressRepository.countByUser_Id(user.getId())).thenReturn(0L);

		AddressDto result = service.create(
				new AddressRequest("Casa", "Calle 1 # 2-3", null, city.getId(), false));

		assertThat(result.isDefault()).isTrue();
		assertThat(result.cityName()).isEqualTo("Cali");
		assertThat(result.cityActive()).isTrue();
	}

	@Test
	void settingDefaultClearsPreviousDefault() {
		Address previous = new Address();
		previous.setId(UUID.randomUUID());
		previous.setUser(user);
		previous.setCity(city);
		previous.setIsDefault(true);
		when(addressRepository.countByUser_Id(user.getId())).thenReturn(1L);
		when(addressRepository.findByUser_IdOrderByIsDefaultDescCreatedAtDesc(user.getId()))
				.thenReturn(List.of(previous));

		AddressDto result = service.create(
				new AddressRequest("Oficina", "Carrera 4 # 5-6", null, city.getId(), true));

		assertThat(result.isDefault()).isTrue();
		assertThat(previous.getIsDefault()).isFalse();
		verify(addressRepository).save(any(Address.class));
	}

	@Test
	void rejectsInactiveCity() {
		city.setIsActive(false);

		assertThatThrownBy(() -> service.create(
				new AddressRequest("Casa", "Calle 1 # 2-3", null, city.getId(), true)))
				.isInstanceOf(ApiException.class)
				.satisfies(ex -> assertThat(((ApiException) ex).getStatus())
						.isEqualTo(HttpStatus.BAD_REQUEST));
	}

	@Test
	void cannotEditAnotherUsersAddress() {
		UUID id = UUID.randomUUID();
		when(addressRepository.findByIdAndUser_Id(id, user.getId())).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.update(id,
				new AddressRequest("Casa", "Calle 1 # 2-3", null, city.getId(), true)))
				.isInstanceOf(ApiException.class)
				.satisfies(ex -> assertThat(((ApiException) ex).getStatus())
						.isEqualTo(HttpStatus.NOT_FOUND));
	}
}
