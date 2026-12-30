package br.com.bicoja.users;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {

    boolean existsByCpf(String cpf);

    boolean existsByEmail(String email);

    Optional<User> findByEmail(String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    Optional<User> findForUpdate(@Param("id") UUID id);

    /** Non-admin users; a null filter is ignored. {@code works} means having a professional profile. */
    @Query("""
            select u from User u
            where u.admin = false
              and (:status is null or u.status = :status)
              and (:works is null
                   or :works = true and exists (select 1 from ProfessionalProfile p where p.userId = u.id)
                   or :works = false and not exists (select 1 from ProfessionalProfile p where p.userId = u.id))
            """)
    Page<User> search(@Param("status") UserStatus status, @Param("works") Boolean works, Pageable pageable);
}
