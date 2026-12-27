package br.com.bicoja.applications;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface JobApplicationRepository extends JpaRepository<JobApplication, UUID> {

    boolean existsByJobIdAndProfessionalId(UUID jobId, UUID professionalId);

    Optional<JobApplication> findByJobIdAndProfessionalId(UUID jobId, UUID professionalId);

    List<JobApplication> findByJobIdOrderByCreatedAt(UUID jobId);

    List<JobApplication> findByProfessionalIdOrderByCreatedAtDesc(UUID professionalId);

    int countByJobId(UUID jobId);
}
