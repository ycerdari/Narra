package io.github.ycerdari.narra.shell;

import io.github.ycerdari.narra.domain.Workspace.Account;
import io.github.ycerdari.narra.domain.Workspace.Role;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AccountSearchTest {
    @Test void thousandAccountsWithCombinedFilters() {
        var rows = IntStream.range(0,1000).mapToObj(i -> new Account("pilot."+i,
                i < 500 ? Role.OFFICER : Role.REVIEWER, i % 2 == 0)).toList();
        assertEquals(1000, AccountsController.matches(rows,"","All roles","All statuses").size());
        assertEquals(250, AccountsController.matches(rows,"PILOT", "HR officer","Enabled").size());
        assertEquals(rows.getLast(), AccountsController.matches(rows," PILOT.999 ", "Read-only reviewer","Disabled").getFirst());
        assertTrue(AccountsController.matches(rows,"999","All roles","Enabled").isEmpty());
    }
}
