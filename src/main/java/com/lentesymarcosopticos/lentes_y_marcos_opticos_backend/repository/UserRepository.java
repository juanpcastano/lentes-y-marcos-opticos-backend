package com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.repository;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.lentesymarcosopticos.lentes_y_marcos_opticos_backend.entity.User;

public interface UserRepository extends JpaRepository<User, UUID> {

	Optional<User> findByPhoneE164(String phoneE164);

	boolean existsByPhoneE164(String phoneE164);

	boolean existsBySoftixClientId(String softixClientId);

	/**
	 * Bloquea la fila y lee el timestamp directamente de la base. Se evita
	 * reutilizar la entidad ya cargada en el contexto de persistencia, que podría
	 * tener un valor viejo después de esperar el bloqueo.
	 */
	@Query(value = "select last_profile_edit_at from users where id = :id for update", nativeQuery = true)
	LocalDateTime lockLastProfileEditAt(@Param("id") UUID id);
}
