package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.City;

public interface CityRepository extends JpaRepository<City, UUID> {

	List<City> findByIsActiveTrueOrderByIsDefaultDescNameAsc();

	List<City> findAllByOrderByIsDefaultDescNameAsc();

	boolean existsByNameIgnoreCase(String name);

	boolean existsByNameIgnoreCaseAndIdNot(String name, UUID id);
}
