package br.com.bicoja.users;

import br.com.bicoja.shared.error.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SocialHandlesTest {

    @ParameterizedTest
    @CsvSource({
            "https://www.linkedin.com/in/joana-silva/, joana-silva",
            "https://br.linkedin.com/in/joana-silva?trk=x, joana-silva",
            "linkedin.com/in/joana-silva, joana-silva",
            "' joana-silva ', joana-silva"})
    void linkedin_linkOrName_returnsName(String raw, String expected) {
        assertEquals(expected, SocialHandles.linkedin(raw));
    }

    @ParameterizedTest
    @CsvSource({
            "https://instagram.com/joanadasilva.faxina?igsh=x, joanadasilva.faxina",
            "https://www.instagram.com/joana_silva/, joana_silva",
            "@joana, joana",
            "joana, joana"})
    void instagram_linkOrName_returnsName(String raw, String expected) {
        assertEquals(expected, SocialHandles.instagram(raw));
    }

    @ParameterizedTest
    @ValueSource(strings = {"jo", "joana silva", "joana.silva", "https://www.linkedin.com/company/bicoja",
            "https://exemplo.com/in/joana-silva"})
    void linkedin_invalid_returns400(String raw) {
        ApiException e = assertThrows(ApiException.class, () -> SocialHandles.linkedin(raw));

        assertEquals(HttpStatus.BAD_REQUEST, e.getStatus());
        assertEquals("Use só letras, números e hífen, como em joana-silva.", e.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {"joana..silva", ".joana", "joana.", "joana silva", "https://exemplo.com/joana",
            "abcdefghijklmnopqrstuvwxyz12345"})
    void instagram_invalid_returns400(String raw) {
        ApiException e = assertThrows(ApiException.class, () -> SocialHandles.instagram(raw));

        assertEquals(HttpStatus.BAD_REQUEST, e.getStatus());
        assertEquals("Use só letras, números, ponto e sublinhado, até 30 caracteres.", e.getMessage());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  "})
    void blank_removesTheLink(String raw) {
        assertNull(SocialHandles.linkedin(raw));
        assertNull(SocialHandles.instagram(raw));
    }

    @Test
    void instagram_thirtyCharacters_isAccepted() {
        String name = "a".repeat(30);

        assertEquals(name, SocialHandles.instagram(name));
    }
}
