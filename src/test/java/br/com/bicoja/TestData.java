package br.com.bicoja;

import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Random but valid data, so tests sharing one database never collide. */
public final class TestData {

    public static final String PASSWORD = "senha-segura-123";

    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
    private static final byte[] JPEG_SIGNATURE = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0};

    private TestData() {
    }

    /** Bytes that start like a PNG file (only the signature is checked by the app). */
    public static byte[] png() {
        return withSignature(PNG_SIGNATURE, 256);
    }

    public static byte[] jpeg() {
        return withSignature(JPEG_SIGNATURE, 256);
    }

    public static byte[] pdf() {
        return withSignature("%PDF-1.7".getBytes(), 256);
    }

    /** A PNG one byte bigger than the 5 MB limit. */
    public static byte[] pngOver5mb() {
        return withSignature(PNG_SIGNATURE, 5 * 1024 * 1024 + 1);
    }

    private static byte[] withSignature(byte[] signature, int size) {
        byte[] bytes = new byte[size];
        System.arraycopy(signature, 0, bytes, 0, signature.length);
        for (int i = signature.length; i < size; i++) {
            bytes[i] = (byte) i;
        }

        return bytes;
    }

    public static String email() {
        return "user-" + UUID.randomUUID() + "@teste.dev";
    }

    /** A random CPF with correct check digits, digits only. */
    public static String cpf() {
        int[] d = new int[11];
        for (int i = 0; i < 9; i++) {
            d[i] = ThreadLocalRandom.current().nextInt(10);
        }
        d[9] = checkDigit(d, 9);
        d[10] = checkDigit(d, 10);
        StringBuilder sb = new StringBuilder();
        for (int digit : d) {
            sb.append(digit);
        }
        String cpf = sb.toString();
        return cpf.chars().distinct().count() == 1 ? cpf() : cpf;
    }

    /** Formats 11 digits as 000.000.000-00. */
    public static String formatCpf(String digits) {
        return digits.substring(0, 3) + "." + digits.substring(3, 6) + "." + digits.substring(6, 9) + "-" + digits.substring(9);
    }

    private static int checkDigit(int[] d, int length) {
        int sum = 0;
        for (int i = 0; i < length; i++) {
            sum += d[i] * (length + 1 - i);
        }
        int rest = (sum * 10) % 11;
        return rest == 10 ? 0 : rest;
    }

    public static String registerJson(String email, String cpf, LocalDate birthDate) {
        return """
                {
                  "name": "Maria Aparecida Souza",
                  "cpf": "%s",
                  "birthDate": "%s",
                  "phone": "65999887766",
                  "email": "%s",
                  "password": "%s",
                  "address": {
                    "cep": "78043000",
                    "street": "Avenida Fernando Corrêa da Costa",
                    "number": "1200",
                    "complement": "Casa 2",
                    "neighborhood": "Boa Esperança",
                    "city": "Cuiabá",
                    "state": "MT"
                  }
                }
                """.formatted(cpf, birthDate, email, PASSWORD);
    }

    public static String registerJson(String email, String cpf) {
        return registerJson(email, cpf, LocalDate.of(1990, 5, 20));
    }
}
