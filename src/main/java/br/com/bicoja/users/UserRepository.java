package br.com.bicoja.users;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {

    boolean existsByCpf(String cpf);

    boolean existsByEmail(String email);

    Optional<User> findByEmail(String email);

    Page<User> findByAdminFalse(Pageable pageable);

    Page<User> findByAdminFalseAndStatus(UserStatus status, Pageable pageable);
}
