package com.pagoflex.roles.repository;

import com.pagoflex.roles.model.Rol;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RolRepository extends JpaRepository<Rol, Long> {

    boolean existsByNombre(String nombre);
}
