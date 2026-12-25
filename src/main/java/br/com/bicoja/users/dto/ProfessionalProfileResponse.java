package br.com.bicoja.users.dto;

import br.com.bicoja.jobs.Category;
import br.com.bicoja.users.ProfessionalProfile;

import java.time.DayOfWeek;
import java.util.List;

public record ProfessionalProfileResponse(
        List<String> skills,

        int radiusKm,

        double lat,

        double lng,

        List<DayOfWeek> availableDays,

        String bio) {

    public static ProfessionalProfileResponse from(ProfessionalProfile profile) {
        return new ProfessionalProfileResponse(
                profile.getSkills().stream().map(Category::getSlug).sorted().toList(),
                profile.getRadiusKm(), profile.getLat(), profile.getLng(),
                profile.getAvailableDays().stream().sorted().toList(), profile.getBio());
    }
}
