package io.github.ycerdari.narra.demo;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

/** Temporary data for the desktop pilot. No credentials or employee data are persisted. */
public final class Workspace {
    public static final String ALL = "All departments";
    public static final List<String> DEPARTMENTS = List.of(
            "Design", "Technology", "Marketing", "Product", "People", "Finance", "Operations");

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
    public record Event(String code, String name, String description, String time) {}

    private final List<Employee> people = new ArrayList<>();
    private final List<Event> history = new ArrayList<>();
    private int sequence = 23;

    public Workspace() {
        seed("Mara Santos", "Product Designer", "Design");
        seed("Luis Reyes", "", "Technology");
        seed("Bea Cruz", "Marketing Specialist", "Marketing");
        seed("Paolo Flores", "Product Manager", "Product");
        seed("Nina Garcia", "HR Specialist", "People");
        seed("Javi Mendoza", "Finance Analyst", "Finance");
        seed("Andrea Lim", "Operations Associate", "Operations");
        seed("Rafael Tan", "IT Support Engineer", "Technology");
    }

    private void seed(String name, String role, String department) {
        int index = people.size();
        String email = index == 4 ? "" : name.toLowerCase(Locale.ROOT).replace(" ", ".") + "@example.com";
        String code = nextCode();
        people.add(new Employee(code, name, role, department, email,
                index == 0 ? "" : "Sam " + name.split(" ")[1], index == 0 ? "" : "Sibling",
                index == 0 ? "" : "0917 000 " + code, index, true));
        sequence++;
    }

    public String nextCode() { return String.format(Locale.ROOT, "%04d", sequence); }
    public List<Employee> people() { return List.copyOf(people); }
    public List<Event> history() { return List.copyOf(history); }

    public Employee get(String code) {
        return people.stream().filter(p -> p.code().equals(code)).findFirst().orElseThrow();
    }

    public static Predicate<Employee> search(String query, String department) {
        String key = query.strip().toLowerCase(Locale.ROOT);
        return p -> (ALL.equals(department) || p.department().equals(department))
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

    public Employee save(Employee original, String name, String position, String department, String email,
                         String contact, String relationship, String phone) {
        boolean newFile = original == null;
        if (name.isBlank()) throw new IllegalArgumentException("Enter an employee name.");
        if (!DEPARTMENTS.contains(department)) throw new IllegalArgumentException("Choose a department.");
        if (!email.isEmpty() && !email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"))
            throw new IllegalArgumentException("Check the email address. For example, name@example.com.");
        if (!email.isEmpty() && people.stream().anyMatch(p -> !p.equals(original) && p.email().equalsIgnoreCase(email)))
            throw new IllegalArgumentException("This email already belongs to an employee. Check inactive files too.");
        if (contact.isEmpty() != phone.isEmpty() || (contact.isEmpty() && !relationship.isEmpty()))
            throw new IllegalArgumentException("Enter both a contact name and a phone number.");
        if (!phone.isEmpty() && !phone.replaceAll("[ ()-]", "").matches("\\+?[0-9]{7,15}"))
            throw new IllegalArgumentException("Enter a phone number with 7 to 15 digits.");
        if (!newFile && (!original.active() || !people.contains(original)))
            throw new IllegalArgumentException("Reopen the current file before editing it.");
        var saved = new Employee(newFile ? nextCode() : original.code(), name, position, department, email,
                contact, relationship, phone, newFile ? -1 : original.portrait(), true);
        if (newFile) {
            people.add(saved);
            sequence++;
            log(saved, "Created employee file");
        } else if (!saved.equals(original)) {
            people.set(people.indexOf(original), saved);
            log(saved, original.contact().isBlank() && !contact.isBlank() ? "Emergency contact added" : "Updated 201 file");
        }
        return saved;
    }

    public Employee changeStatus(Employee p) {
        var changed = new Employee(p.code(), p.name(), p.role(), p.department(), p.email(),
                p.contact(), p.relationship(), p.phone(), p.portrait(), !p.active());
        people.set(people.indexOf(p), changed);
        log(changed, changed.active() ? "Reactivated employee" : "Marked employee inactive");
        return changed;
    }

    private void log(Employee person, String event) {
        history.addFirst(new Event(person.code(), person.name(), event,
                LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))));
    }
}
