package dadic.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PolicyTest {

    @Test
    void idIsTrimmedAndLowercased() {
        assertEquals("hong.gd@company.com", IdPolicy.normalize("  Hong.GD@Company.COM "));
        assertEquals("", IdPolicy.normalize(null));
    }

    @Test
    void idMustBeEmailWithinHundredCharacters() {
        assertTrue(IdPolicy.isValid("hong.gd+tag@sub.company.co.kr"));
        assertFalse(IdPolicy.isValid("hong"));
        assertFalse(IdPolicy.isValid("hong@company"));
        assertFalse(IdPolicy.isValid("hong @company.com"));
        assertFalse(IdPolicy.isValid("한글@company.com"));
        assertFalse(IdPolicy.isValid("Hong@company.com"));
        assertFalse(IdPolicy.isValid(null));
        String tooLong = "a".repeat(90) + "@company.com";
        assertFalse(IdPolicy.isValid(tooLong));
    }

    @Test
    void passwordRule() {
        assertNull(PasswordPolicy.check("Abc123!x"));
        assertNull(PasswordPolicy.check("a1!"));
        assertNotNull(PasswordPolicy.check("1abc!"));
        assertNotNull(PasswordPolicy.check("Abcdefg1"));
        assertNotNull(PasswordPolicy.check("Abcdefg!"));
        assertNotNull(PasswordPolicy.check(""));
        assertNotNull(PasswordPolicy.check(null));
        assertNotNull(PasswordPolicy.check("A1!" + "x".repeat(70)));
        assertNotNull(PasswordPolicy.check("A1!" + "가".repeat(30)));
    }
}
