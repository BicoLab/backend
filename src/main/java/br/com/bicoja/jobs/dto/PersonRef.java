package br.com.bicoja.jobs.dto;

import br.com.bicoja.users.User;

import java.util.UUID;

/** One side of a job, with a short name such as "Cláudia M.". */
public record PersonRef(
        UUID id,

        String name) {

    public static PersonRef from(User user) {
        return new PersonRef(user.getId(), shortName(user.getName()));
    }

    private static String shortName(String fullName) {
        String[] names = fullName.trim().split("\\s+");
        if (names.length == 1) {
            return names[0];
        }

        return names[0] + " " + names[names.length - 1].charAt(0) + ".";
    }
}
