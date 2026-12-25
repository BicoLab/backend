package br.com.bicoja.users.dto;

/** Each value is a profile link or just the user name; blank removes it. */
public record SocialRequest(
        String linkedin,

        String instagram) {
}
