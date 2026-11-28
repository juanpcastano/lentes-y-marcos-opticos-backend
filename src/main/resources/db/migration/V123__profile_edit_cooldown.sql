-- Cooldown de edición del perfil. Solo se actualiza después de una escritura
-- exitosa en Softix, para no bloquear al usuario por intentos fallidos.
ALTER TABLE users
    ADD COLUMN last_profile_edit_at TIMESTAMP;
