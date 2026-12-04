package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.CityDto;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.CityRequest;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.service.CityService;

import jakarta.validation.Valid;
import lombok.AllArgsConstructor;

/** Administración de la lista de ciudades de entrega (solo ADMIN). */
@RestController
@RequestMapping("/api/admin/cities")
@AllArgsConstructor
public class AdminCityController {

	private final CityService cityService;

	@GetMapping
	public ResponseEntity<List<CityDto>> list() {
		return ResponseEntity.ok(cityService.getAllCities());
	}

	@PostMapping
	public ResponseEntity<CityDto> create(@Valid @RequestBody CityRequest request) {
		return ResponseEntity.status(201).body(cityService.create(request));
	}

	@PutMapping("/{id}")
	public ResponseEntity<CityDto> update(@PathVariable UUID id,
			@Valid @RequestBody CityRequest request) {
		return ResponseEntity.ok(cityService.update(id, request));
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> delete(@PathVariable UUID id) {
		cityService.delete(id);
		return ResponseEntity.noContent().build();
	}
}
