package io.github.ycerdari.narra.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

/** Read-only data for one signed-in user. Changes always go through the pilot service. */
public record Workspace(List<Employee> people, List<Event> history, List<String> departments, List<String> positions,
                        String nextCode, List<Account> accounts, List<String> audit) {
    public enum Role {
        ADMIN("HR administrator"), OFFICER("HR officer"), REVIEWER("Read-only reviewer");
        private final String label;
        Role(String label) { this.label = label; }
        @Override public String toString() { return label; }
    }
    public record Account(String username, Role role, boolean enabled) {
        @Override public String toString() { return username + "   ·   " + role + (enabled ? "" : "   ·   Disabled"); }
    }

    public Workspace {
        people = List.copyOf(people);
        history = List.copyOf(history);
        departments = List.copyOf(departments);
        positions = List.copyOf(positions);
        accounts = List.copyOf(accounts);
        audit = List.copyOf(audit);
    }
    public static Workspace empty() {
        return new Workspace(List.of(), List.of(), List.of(), List.of(), "", List.of(), List.of());
    }
    public static final String ALL = "All departments";
    public enum Issue {
        CONTACT("Missing emergency contact", "Emergency contact", "Add a contact name and phone number."),
        POSITION("Position not assigned", "Position", "Enter the employee’s current position."),
        EMAIL("Missing work email", "Work email", "Add the employee’s work email address.");
        public final String label, title, instruction;
        Issue(String label, String title, String instruction) {
            this.label = label;
            this.title = title;
            this.instruction = instruction;
        }
    }

    public record Task(Employee person, Issue issue) {}
    public record Event(String code, String description, String time, String actor, String details) {}

    public Employee get(String code) {
        return people.stream().filter(p -> p.code().equals(code)).findFirst().orElseThrow();
    }

    public static Predicate<Employee> search(String query, String department) {
        String key = query.strip().toLowerCase(Locale.ROOT);
        return p -> (department == null || ALL.equals(department) || p.department().equals(department))
                && (p.name() + " " + p.code() + " " + p.email() + " " + p.role())
                .toLowerCase(Locale.ROOT).contains(key);
    }

    public List<Task> tasks() {
        var tasks = new ArrayList<Task>();
        for (var p : people) {
            if (!p.active()) continue;
            if (p.contact().isBlank() || p.phone().isBlank()) tasks.add(new Task(p, Issue.CONTACT));
            if (p.role().isBlank()) tasks.add(new Task(p, Issue.POSITION));
            if (p.email().isBlank()) tasks.add(new Task(p, Issue.EMAIL));
        }
        return tasks;
    }

}
