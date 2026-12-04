package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.AddressDto;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.dto.AddressRequest;
import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.service.AddressService;

import jakarta.validation.Valid;
import lombok.AllArgsConstructor;

/** Direcciones del usuario autenticado. */
@RestController
@RequestMapping("/api/addresses")
@AllArgsConstructor
public class AddressController {

	private final AddressService addressService;

	@GetMapping
	public ResponseEntity<List<AddressDto>> list() {
		return ResponseEntity.ok(addressService.list());
	}

	@PostMapping
	public ResponseEntity<AddressDto> create(@Valid @RequestBody AddressRequest request) {
		return ResponseEntity.status(201).body(addressService.create(request));
	}

	@PutMapping("/{id}")
	public ResponseEntity<AddressDto> update(@PathVariable UUID id,
			@Valid @RequestBody AddressRequest request) {
		return ResponseEntity.ok(addressService.update(id, request));
	}

	@PatchMapping("/{id}/default")
	public ResponseEntity<AddressDto> setDefault(@PathVariable UUID id) {
		return ResponseEntity.ok(addressService.setDefault(id));
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> delete(@PathVariable UUID id) {
		addressService.delete(id);
		return ResponseEntity.noContent().build();
	}
}
