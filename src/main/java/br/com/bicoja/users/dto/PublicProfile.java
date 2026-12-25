package br.com.bicoja.users.dto;

import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

/** What anyone in the app sees of a person. Never add CPF, phone, e-mail or address here. */
public record PublicProfile(
        UUID id,

        String name,

        String neighborhood,

        YearMonth memberSince,

        List<String> skills,

        String linkedinUser,

        String instagramUser,

        RatingSummary asProfessional,

        RatingSummary asClient) {
}
