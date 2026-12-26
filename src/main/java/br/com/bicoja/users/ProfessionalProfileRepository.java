package br.com.bicoja.users;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface ProfessionalProfileRepository extends JpaRepository<ProfessionalProfile, UUID> {

    /** Users who can use the app and offer this category, on this day, within their own radius of the place. */
    @Query(value = """
            select p.user_id
            from professional_profiles p
            join users u on u.id = p.user_id and u.status in ('PENDING_REVIEW', 'APPROVED')
            join professional_skills s on s.user_id = p.user_id and s.category_slug = :category
            join professional_available_days d on d.user_id = p.user_id and d.day_of_week = :day
            where distance_km(p.lat, p.lng, :lat, :lng) <= p.radius_km
            """, nativeQuery = true)
    List<UUID> findMatching(@Param("category") String category, @Param("day") String day,
                            @Param("lat") double lat, @Param("lng") double lng);
}
