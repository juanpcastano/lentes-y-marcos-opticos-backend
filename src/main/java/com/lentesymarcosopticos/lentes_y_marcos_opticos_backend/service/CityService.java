package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.service;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.CityDto;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.CityRequest;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.City;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.exception.ApiException;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.repository.CityRepository;

import lombok.AllArgsConstructor;

/**
 * Lista de ciudades de entrega. El público solo ve las activas; el admin
 * gestiona la lista completa. Cali es la ciudad predeterminada y no se puede
 * eliminar ni desactivar.
 */
@Service
@AllArgsConstructor
public class CityService {

	private static final String DEFAULT_DEPARTMENT = "Valle del Cauca";

	private final CityRepository cityRepository;

	@Transactional(readOnly = true)
	public List<CityDto> getActiveCities() {
		return cityRepository.findByIsActiveTrueOrderByIsDefaultDescNameAsc().stream()
				.map(this::toDto)
				.toList();
	}

	@Transactional(readOnly = true)
	public List<CityDto> getAllCities() {
		return cityRepository.findAllByOrderByIsDefaultDescNameAsc().stream()
				.map(this::toDto)
				.toList();
	}

	@Transactional
	public CityDto create(CityRequest request) {
		String name = request.name().trim();
		if (cityRepository.existsByNameIgnoreCase(name)) {
			throw new ApiException(HttpStatus.CONFLICT, "Ya existe una ciudad con ese nombre");
		}
		City city = new City();
		city.setName(name);
		city.setDepartment(normalizeDepartment(request.department()));
		city.setIsActive(request.active() == null || request.active());
		city.setIsDefault(false);
		return toDto(cityRepository.save(city));
	}

	@Transactional
	public CityDto update(UUID id, CityRequest request) {
		City city = cityRepository.findById(id)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Ciudad no encontrada"));
		String name = request.name().trim();
		if (cityRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
			throw new ApiException(HttpStatus.CONFLICT, "Ya existe una ciudad con ese nombre");
		}
		if (Boolean.FALSE.equals(request.active()) && Boolean.TRUE.equals(city.getIsDefault())) {
			throw new ApiException(HttpStatus.CONFLICT,
					"La ciudad predeterminada no se puede desactivar");
		}
		city.setName(name);
		if (request.department() != null && !request.department().isBlank()) {
			city.setDepartment(request.department().trim());
		}
		if (request.active() != null) {
			city.setIsActive(request.active());
		}
		return toDto(city);
	}

	@Transactional
	public void delete(UUID id) {
		City city = cityRepository.findById(id)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Ciudad no encontrada"));
		if (Boolean.TRUE.equals(city.getIsDefault())) {
			throw new ApiException(HttpStatus.CONFLICT,
					"La ciudad predeterminada no se puede eliminar");
		}
		cityRepository.delete(city);
	}

	private String normalizeDepartment(String department) {
		return department == null || department.isBlank()
				? DEFAULT_DEPARTMENT
				: department.trim();
	}

	private CityDto toDto(City city) {
		return new CityDto(city.getId(), city.getName(), city.getDepartment(),
				Boolean.TRUE.equals(city.getIsActive()),
				Boolean.TRUE.equals(city.getIsDefault()));
	}
}
