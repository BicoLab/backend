package br.com.bicoja.users;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ProfessionalProfileRepository extends JpaRepository<ProfessionalProfile, UUID> {
}
