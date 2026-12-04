package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.service;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.AddressDto;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.AddressRequest;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.Address;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.City;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.User;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.exception.ApiException;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.repository.AddressRepository;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.repository.CityRepository;

import lombok.AllArgsConstructor;

/**
 * Direcciones locales del usuario autenticado. El acceso siempre se acota por
 * `user_id`; una dirección ajena se reporta como inexistente.
 */
@Service
@AllArgsConstructor
public class AddressService {

	private final AddressRepository addressRepository;
	private final CityRepository cityRepository;
	private final AuthService authService;

	@Transactional(readOnly = true)
	public List<AddressDto> list() {
		User user = authService.currentUser();
		return addressRepository.findByUser_IdOrderByIsDefaultDescCreatedAtDesc(user.getId())
				.stream()
				.map(this::toDto)
				.toList();
	}

	@Transactional
	public AddressDto create(AddressRequest request) {
		User user = authService.currentUser();
		City city = activeCity(request.cityId());
		boolean firstAddress = addressRepository.countByUser_Id(user.getId()) == 0;
		boolean isDefault = firstAddress || Boolean.TRUE.equals(request.isDefault());

		if (isDefault) {
			clearDefaults(user);
			addressRepository.flush();
		}

		Address address = new Address();
		address.setUser(user);
		address.setCity(city);
		address.setLabel(request.label().trim());
		address.setStreet(request.street().trim());
		address.setDetails(trimOrNull(request.details()));
		address.setIsDefault(isDefault);
		return toDto(addressRepository.save(address));
	}

	@Transactional
	public AddressDto update(UUID id, AddressRequest request) {
		User user = authService.currentUser();
		Address address = addressRepository.findByIdAndUser_Id(id, user.getId())
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Dirección no encontrada"));
		City city = activeCity(request.cityId());

		if (Boolean.TRUE.equals(request.isDefault()) && !Boolean.TRUE.equals(address.getIsDefault())) {
			clearDefaults(user);
			addressRepository.flush();
			address.setIsDefault(true);
		} else if (Boolean.FALSE.equals(request.isDefault())) {
			address.setIsDefault(false);
		}

		address.setCity(city);
		address.setLabel(request.label().trim());
		address.setStreet(request.street().trim());
		address.setDetails(trimOrNull(request.details()));
		return toDto(address);
	}

	@Transactional
	public AddressDto setDefault(UUID id) {
		User user = authService.currentUser();
		Address address = addressRepository.findByIdAndUser_Id(id, user.getId())
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Dirección no encontrada"));
		clearDefaults(user);
		addressRepository.flush();
		address.setIsDefault(true);
		return toDto(address);
	}

	@Transactional
	public void delete(UUID id) {
		User user = authService.currentUser();
		Address address = addressRepository.findByIdAndUser_Id(id, user.getId())
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Dirección no encontrada"));
		addressRepository.delete(address);
	}

	private City activeCity(UUID cityId) {
		City city = cityRepository.findById(cityId)
				.orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Ciudad no válida"));
		if (!Boolean.TRUE.equals(city.getIsActive())) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "La ciudad seleccionada no está activa");
		}
		return city;
	}

	private void clearDefaults(User user) {
		for (Address other : addressRepository.findByUser_IdOrderByIsDefaultDescCreatedAtDesc(user.getId())) {
			if (Boolean.TRUE.equals(other.getIsDefault())) {
				other.setIsDefault(false);
			}
		}
	}

	private AddressDto toDto(Address address) {
		City city = address.getCity();
		return new AddressDto(address.getId(), address.getLabel(), address.getStreet(),
				address.getDetails(), Boolean.TRUE.equals(address.getIsDefault()),
				city.getId(), city.getName(), city.getDepartment(),
				Boolean.TRUE.equals(city.getIsActive()));
	}

	private String trimOrNull(String value) {
		if (value == null || value.isBlank()) {
			return null;
		}
		return value.trim();
	}
}
