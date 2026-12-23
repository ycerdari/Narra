package io.github.ycerdari.narra.domain;

import org.junit.jupiter.api.Test;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class WorkspaceTest {
    @Test void rightmostNumberIncludingPaddingAndCarry() {
        IdGenerator generator = new SmartCounter();
        assertEquals("0024", generator.next("0023"));
        assertEquals("334ZZ", generator.next("333ZZ"));
        assertEquals("ABC146DEF", generator.next("ABC145DEF"));
        assertEquals("001ABC124XYZ", generator.next("001ABC123XYZ"));
        assertEquals("AA33CC44EZ004", generator.next("AA33CC44EZ003"));
        assertEquals("A100Z", generator.next("A99Z"));
        assertThrows(IllegalArgumentException.class, () -> generator.next("ABC"));
    }

    @Test void draftValidatesContactPairsAndEmail() {
        assertThrows(IllegalArgumentException.class, () -> draft("name@domain", "", "", null));
        assertThrows(IllegalArgumentException.class, () -> draft("", "Relative", "", null));
        assertThrows(IllegalArgumentException.class, () -> draft("", "", "09170000000", null));
        assertThrows(IllegalArgumentException.class, () -> draft("", "Relative", "letters", null));
        assertThrows(IllegalArgumentException.class, () -> draft("", "", "", LocalDate.now().plusYears(5)));
        assertEquals("one@example.com", draft(" ONE@example.com ", "Relative", "+63 917 000 0000", null).email());
    }

    private Draft draft(String email, String contact, String phone, LocalDate start) {
        return new Draft("Test", "", "Design", email, contact, "", phone, "", "", "", start);
    }
}
