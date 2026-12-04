package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.CityDto;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.service.CityService;

import lombok.AllArgsConstructor;

/** Ciudades activas para el formulario público de direcciones. */
@RestController
@RequestMapping("/api/cities")
@AllArgsConstructor
public class CityController {

	private final CityService cityService;

	@GetMapping
	public ResponseEntity<List<CityDto>> list() {
		return ResponseEntity.ok(cityService.getActiveCities());
	}
}
