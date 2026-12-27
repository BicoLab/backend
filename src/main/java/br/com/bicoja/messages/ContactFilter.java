package br.com.bicoja.messages;

import java.util.regex.Pattern;

/** Finds phone numbers and social networks in a text, which people may not exchange before the payment. */
public final class ContactFilter {

    /** Eight digits or more, even with spaces, dots, hyphens or parentheses between them. */
    private static final Pattern PHONE = Pattern.compile("(\\d[\\s.\\-()]*){8,}");

    /** "insta" only counts alone or in "instagram", so that "instalar" and "instante" are accepted. */
    private static final Pattern SOCIAL = Pattern.compile("whats|zap|wpp|insta(gram|(?!\\p{L}))|@\\w{3,}",
            Pattern.CASE_INSENSITIVE);

    private ContactFilter() {
    }

    public static boolean containsContact(String text) {
        return PHONE.matcher(text).find() || SOCIAL.matcher(text).find();
    }
}
