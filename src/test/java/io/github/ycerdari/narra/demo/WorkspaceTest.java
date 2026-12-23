package io.github.ycerdari.narra.demo;

import org.junit.jupiter.api.Test;
import java.util.List;

import static io.github.ycerdari.narra.demo.Workspace.Issue.*;
import static org.junit.jupiter.api.Assertions.*;

class WorkspaceTest {
    private final Workspace data = new Workspace();

    @Test void contactClosesExactlyOneTaskWithoutRecordingTheContactInHistory() {
        assertEquals(List.of(CONTACT, POSITION, EMAIL),
                data.tasks().stream().map(Workspace.Task::issue).toList());
        var p = data.get("0023");
        var edited = data.save(p, p.name(), p.role(), p.department(), p.email(),
                "Test relative", "Sister", "+63 917 000 0023");
        assertEquals("0023", edited.code());
        assertEquals(edited, data.get(p.code()));
        assertEquals(List.of(POSITION, EMAIL), data.tasks().stream().map(Workspace.Task::issue).toList());
        assertEquals("Emergency contact added", data.history().getFirst().description());
        assertFalse(data.history().toString().contains(edited.contact()));
        assertFalse(data.history().toString().contains(edited.phone()));
        assertEquals(3, new Workspace().tasks().size());
    }

    @Test void invalidInputsDoNotConsumeAnIdOrChangeTheSession() {
        for (String bad : List.of("invalid", "staff@sample", "MARA.SANTOS@example.com")) {
            assertThrows(IllegalArgumentException.class, () ->
                    data.save(null, "New employee", "", "Design", bad, "", "", ""));
        }
        assertThrows(IllegalArgumentException.class, () ->
                data.save(null, " ", "", "Design", "", "", "", ""));
        assertThrows(IllegalArgumentException.class, () ->
                data.save(null, "Test", "", "Design", "", "Relative", "", ""));
        assertThrows(IllegalArgumentException.class, () ->
                data.save(null, "Test", "", "Design", "", "Relative", "", "555!"));
        assertTrue(data.history().isEmpty());
        var saved = data.save(null, "Test Person", "", "Design", "", "", "", "");
        assertEquals("0031", saved.code());
        assertEquals("0032", data.nextCode());
        assertEquals("TP", saved.initials());
        assertEquals(9, data.people().size());
        assertEquals(6, data.tasks().size());
    }

    @Test void archivedEmployeesKeepTheirIdAndHistoryAndCanBeReactivated() {
        var original = data.get("0024");
        var archived = data.changeStatus(original);
        assertFalse(archived.active());
        assertEquals(2, data.tasks().size());
        assertThrows(IllegalArgumentException.class, () -> data.save(original, original.name(),
                "Developer", original.department(), original.email(), "", "", ""));
        assertEquals(original, data.changeStatus(archived));
        assertEquals(3, data.tasks().size());
        assertEquals(2, data.history().size());
        assertEquals("Reactivated employee", data.history().getFirst().description());
    }

    @Test void searchCombinesDepartmentAndCaseInsensitiveText() {
        var p = data.get("0023");
        assertTrue(Workspace.search("  MARa ", "Design").test(p));
        assertTrue(Workspace.search("0023", Workspace.ALL).test(p));
        assertFalse(Workspace.search("Mara", "People").test(p));
        assertFalse(Workspace.search("0917", Workspace.ALL).test(data.get("0024")));
    }
}
