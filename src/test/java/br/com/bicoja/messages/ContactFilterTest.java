package br.com.bicoja.messages;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ContactFilterTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "me chama no 65 99118-1188",
            "(65) 9 9118 1188",
            "65.99118.1188",
            "3622-1188",
            "chama no zap",
            "Me chama no WhatsApp",
            "tem wpp?",
            "meu insta é @joana.faxina",
            "me segue no Instagram",
            "insta: joana",
            "insta_joana",
            "é @joana"})
    void findsContact(String text) {
        assertTrue(ContactFilter.containsContact(text));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Chego às 7h, são uns 12 metros",
            "Fica R$ 220,00",
            "Posso instalar a torneira e o chuveiro",
            "A instalação leva um instante",
            "Dia 13/12, das 7h às 12h"})
    void acceptsOrdinaryText(String text) {
        assertFalse(ContactFilter.containsContact(text));
    }
}
