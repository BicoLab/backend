package br.com.bicoja.users;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CpfTest {

    @Test
    void isValid_acceptsFormattedAndDigitsOnly() {
        assertTrue(Cpf.isValid("529.982.247-25"));
        assertTrue(Cpf.isValid("52998224725"));
    }

    @Test
    void isValid_rejectsAllSameDigits() {
        assertFalse(Cpf.isValid("111.111.111-11"));
    }

    @Test
    void isValid_rejectsWrongCheckDigit() {
        assertFalse(Cpf.isValid("529.982.247-24"));
    }

    @Test
    void isValid_rejectsWrongLengthAndNull() {
        assertFalse(Cpf.isValid("5299822472"));
        assertFalse(Cpf.isValid(null));
    }

    @Test
    void normalize_keepsDigitsOnly() {
        assertEquals("52998224725", Cpf.normalize("529.982.247-25"));
    }
}
