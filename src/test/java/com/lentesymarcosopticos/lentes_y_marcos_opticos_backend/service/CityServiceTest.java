package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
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

import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.CityDto;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.CityRequest;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.City;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.exception.ApiException;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.repository.CityRepository;

@ExtendWith(MockitoExtension.class)
class CityServiceTest {

	@Mock
	private CityRepository cityRepository;

	private CityService service;

	@BeforeEach
	void setUp() {
		service = new CityService(cityRepository);
	}

	@Test
	void createsCityWithDefaultDepartment() {
		when(cityRepository.existsByNameIgnoreCase("Palmira")).thenReturn(false);
		lenient().when(cityRepository.save(any(City.class))).thenAnswer(invocation -> {
			City city = invocation.getArgument(0);
			city.setId(UUID.randomUUID());
			return city;
		});

		CityDto result = service.create(new CityRequest("Palmira", null, true));

		assertThat(result.name()).isEqualTo("Palmira");
		assertThat(result.department()).isEqualTo("Valle del Cauca");
		assertThat(result.active()).isTrue();
		assertThat(result.isDefault()).isFalse();
	}

	@Test
	void rejectsDuplicateName() {
		when(cityRepository.existsByNameIgnoreCase("Cali")).thenReturn(true);

		assertThatThrownBy(() -> service.create(new CityRequest("Cali", "Valle", true)))
				.isInstanceOf(ApiException.class)
				.satisfies(ex -> assertThat(((ApiException) ex).getStatus())
						.isEqualTo(HttpStatus.CONFLICT));
	}

	@Test
	void cannotDeleteDefaultCity() {
		City city = new City();
		city.setId(UUID.randomUUID());
		city.setIsDefault(true);
		when(cityRepository.findById(city.getId())).thenReturn(Optional.of(city));

		assertThatThrownBy(() -> service.delete(city.getId()))
				.isInstanceOf(ApiException.class)
				.satisfies(ex -> assertThat(((ApiException) ex).getStatus())
						.isEqualTo(HttpStatus.CONFLICT));
		verify(cityRepository, never()).delete(any(City.class));
	}

	@Test
	void deletesNonDefaultCity() {
		City city = new City();
		city.setId(UUID.randomUUID());
		city.setIsDefault(false);
		when(cityRepository.findById(city.getId())).thenReturn(Optional.of(city));

		service.delete(city.getId());

		verify(cityRepository).delete(city);
	}

	@Test
	void cannotDeactivateDefaultCity() {
		City city = new City();
		city.setId(UUID.randomUUID());
		city.setIsDefault(true);
		city.setIsActive(true);
		when(cityRepository.findById(city.getId())).thenReturn(Optional.of(city));

		assertThatThrownBy(() -> service.update(city.getId(),
				new CityRequest("Cali", "Valle del Cauca", false)))
				.isInstanceOf(ApiException.class)
				.satisfies(ex -> assertThat(((ApiException) ex).getStatus())
						.isEqualTo(HttpStatus.CONFLICT));
	}

	@Test
	void publicListOnlyReturnsActiveCities() {
		City active = new City();
		active.setId(UUID.randomUUID());
		active.setName("Cali");
		active.setDepartment("Valle del Cauca");
		active.setIsActive(true);
		active.setIsDefault(true);
		when(cityRepository.findByIsActiveTrueOrderByIsDefaultDescNameAsc())
				.thenReturn(List.of(active));

		List<CityDto> result = service.getActiveCities();

		assertThat(result).hasSize(1);
		assertThat(result.get(0).name()).isEqualTo("Cali");
		assertThat(result.get(0).isDefault()).isTrue();
	}
}
