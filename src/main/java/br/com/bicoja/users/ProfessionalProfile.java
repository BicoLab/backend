package br.com.bicoja.users;

import br.com.bicoja.jobs.Category;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;

import java.time.DayOfWeek;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** What a person offers as a professional. An account can work only if it has one. */
@Entity
@Table(name = "professional_profiles")
public class ProfessionalProfile {

    @Id
    private UUID userId;

    /** Loaded with one extra query for the whole result, even in lists. */
    @ManyToMany(fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT)
    @JoinTable(name = "professional_skills",
            joinColumns = @JoinColumn(name = "user_id"),
            inverseJoinColumns = @JoinColumn(name = "category_slug"))
    private Set<Category> skills = new HashSet<>();

    private int radiusKm;
    private double lat;
    private double lng;

    @ElementCollection(fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT)
    @CollectionTable(name = "professional_available_days", joinColumns = @JoinColumn(name = "user_id"))
    @Column(name = "day_of_week")
    @Enumerated(EnumType.STRING)
    private Set<DayOfWeek> availableDays = new HashSet<>();

    private String bio;

    protected ProfessionalProfile() {
    }

    public ProfessionalProfile(UUID userId) {
        this.userId = userId;
    }

    void update(Collection<Category> skills, int radiusKm, double lat, double lng,
                Collection<DayOfWeek> availableDays, String bio) {
        this.skills.clear();
        this.skills.addAll(skills);
        this.radiusKm = radiusKm;
        this.lat = lat;
        this.lng = lng;
        this.availableDays.clear();
        this.availableDays.addAll(availableDays);
        this.bio = bio;
    }

    public UUID getUserId() { return userId; }
    public Set<Category> getSkills() { return skills; }
    public int getRadiusKm() { return radiusKm; }
    public double getLat() { return lat; }
    public double getLng() { return lng; }
    public Set<DayOfWeek> getAvailableDays() { return availableDays; }
    public String getBio() { return bio; }

    /** The skills as people read them, in alphabetical order. */
    public List<String> skillNames() {
        return skills.stream().map(Category::getName).sorted().toList();
    }
}
