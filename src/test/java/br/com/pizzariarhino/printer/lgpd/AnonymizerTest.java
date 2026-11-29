package br.com.pizzariarhino.printer.lgpd;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class AnonymizerTest {

    @Test
    void initials() {
        assertEquals("M. D. S.", Anonymizer.initials("Maria da Silva"));
        assertEquals("J.", Anonymizer.initials("  joão "));
        assertEquals("M.", Anonymizer.initials("M."), "já anonimizado continua igual");
        assertNull(Anonymizer.initials(" "));
        assertNull(Anonymizer.initials(null));
    }

    @Test
    void lastDigits() {
        assertEquals("****8888", Anonymizer.lastDigits("(41) 9 9999-8888"));
        assertEquals("****8888", Anonymizer.lastDigits("****8888"));
        assertEquals("****12", Anonymizer.lastDigits("12"));
        assertNull(Anonymizer.lastDigits("sem"));
        assertNull(Anonymizer.lastDigits(null));
    }
}
