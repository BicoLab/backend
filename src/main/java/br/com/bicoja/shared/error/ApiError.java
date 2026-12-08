package br.com.bicoja.shared.error;

import java.util.Map;

/** The single JSON shape every error response uses. */
public record ApiError(String message, Map<String, String> fields) {

    public static ApiError of(String message) {
        return new ApiError(message, Map.of());
    }
}
