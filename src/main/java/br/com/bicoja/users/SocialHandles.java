package br.com.bicoja.users;

import br.com.bicoja.shared.error.ApiException;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Turns a social network link, or a bare user name, into just the user name. */
public final class SocialHandles {

    private static final Pattern LINKEDIN_LINK = link("linkedin\\.com/in/");
    private static final Pattern INSTAGRAM_LINK = link("instagram\\.com/");
    private static final Pattern LINKEDIN_USER = Pattern.compile("[A-Za-z0-9-]{3,100}");
    private static final Pattern INSTAGRAM_USER =
            Pattern.compile("(?!.*\\.\\.)(?!\\.)(?!.*\\.$)[A-Za-z0-9._]{1,30}");

    private SocialHandles() {
    }

    /** The LinkedIn user name, or null when {@code raw} is blank. */
    public static String linkedin(String raw) {
        return parse(raw, LINKEDIN_LINK, LINKEDIN_USER, "Use só letras, números e hífen, como em joana-silva.");
    }

    /** The Instagram user name without the @, or null when {@code raw} is blank. */
    public static String instagram(String raw) {
        String withoutAt = raw == null ? null : raw.strip().replaceFirst("^@", "");

        return parse(withoutAt, INSTAGRAM_LINK, INSTAGRAM_USER,
                "Use só letras, números, ponto e sublinhado, até 30 caracteres.");
    }

    private static String parse(String raw, Pattern link, Pattern user, String errorMessage) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        Matcher matcher = link.matcher(raw.strip());
        String name = matcher.matches() ? matcher.group(1) : raw.strip();
        if (!user.matcher(name).matches()) {
            throw ApiException.badRequest(errorMessage);
        }

        return name;
    }

    /** A link to the site, with or without https:// and a subdomain; group 1 is the user name. */
    private static Pattern link(String siteAndPath) {
        return Pattern.compile("(?:https?://)?(?:[a-z]+\\.)?" + siteAndPath + "([^/?#]*)(?:[/?#].*)?",
                Pattern.CASE_INSENSITIVE);
    }
}
