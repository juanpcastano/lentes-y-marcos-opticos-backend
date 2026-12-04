package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.Address;

public interface AddressRepository extends JpaRepository<Address, UUID> {

	List<Address> findByUser_IdOrderByIsDefaultDescCreatedAtDesc(UUID userId);

	Optional<Address> findByIdAndUser_Id(UUID id, UUID userId);

	long countByUser_Id(UUID userId);
}
