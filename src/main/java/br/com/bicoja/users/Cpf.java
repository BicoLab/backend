package br.com.bicoja.users;

/** Brazilian CPF helpers: digits-only normalization and check-digit validation. */
public final class Cpf {

    private Cpf() {
    }

    public static String normalize(String raw) {
        return raw == null ? "" : raw.replaceAll("\\D", "");
    }

    /** Shows only the six middle digits: {@code ***.982.247-**}. */
    public static String mask(String raw) {
        String cpf = normalize(raw);

        return "***." + cpf.substring(3, 6) + "." + cpf.substring(6, 9) + "-**";
    }

    public static boolean isValid(String raw) {
        String cpf = normalize(raw);
        if (cpf.length() != 11 || cpf.chars().distinct().count() == 1) {
            return false;
        }
        return checkDigit(cpf, 9) == cpf.charAt(9) - '0'
                && checkDigit(cpf, 10) == cpf.charAt(10) - '0';
    }

    /** Check digit computed over the first {@code length} digits (weights length+1 down to 2). */
    private static int checkDigit(String cpf, int length) {
        int sum = 0;
        for (int i = 0; i < length; i++) {
            sum += (cpf.charAt(i) - '0') * (length + 1 - i);
        }
        int rest = (sum * 10) % 11;
        return rest == 10 ? 0 : rest;
    }
}
