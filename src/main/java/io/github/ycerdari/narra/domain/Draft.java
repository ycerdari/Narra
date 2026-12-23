package io.github.ycerdari.narra.domain;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

public record Draft(String name, String role, String department, String email, String contact, String relationship,
                    String phone, String mobile, String civilStatus, String type, LocalDate start) {
    public static final List<String> TYPES = List.of("", "Regular", "Probationary", "Project", "Fixed-term", "Part-time", "Seasonal", "Intern");
    public static final List<String> CIVIL = List.of("", "Single", "Married", "Widowed", "Separated", "Annulled", "Other");

    public Draft {
        name = required(name, "Full name", 120);
        role = field(role, "Position", 100);
        department = required(department, "Department", 80);
        email = field(email, "Work email", 180).toLowerCase(Locale.ROOT);
        if (!email.isEmpty() && !email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"))
            throw new IllegalArgumentException("Check the work email address.");
        contact = field(contact, "Contact name", 120);
        relationship = field(relationship, "Relationship", 60);
        phone = number(phone, "Contact phone");
        mobile = number(mobile, "Mobile number");
        if (contact.isBlank() != phone.isBlank() || (contact.isBlank() && !relationship.isBlank()))
            throw new IllegalArgumentException("Enter both a contact name and phone number.");
        if (!TYPES.contains(type) || !CIVIL.contains(civilStatus))
            throw new IllegalArgumentException("Select an employment type and civil status from the lists.");
        if (start != null && (start.getYear() < 1900 || start.isAfter(LocalDate.now().plusYears(1))))
            throw new IllegalArgumentException("Check the employment start date.");
    }

    public static String required(String raw, String label, int length) {
        String value = field(raw, label, length);
        if (value.isEmpty()) throw new IllegalArgumentException(label + " is required.");
        return value;
    }

    private static String field(String raw, String label, int length) {
        String value = raw == null ? "" : raw.strip();
        if (value.length() > length || value.chars().anyMatch(Character::isISOControl))
            throw new IllegalArgumentException("Check " + label + " (up to " + length + " characters).");
        return value;
    }

    private static String number(String raw, String label) {
        String value = field(raw, label, 32);
        if (!value.isEmpty() && !value.replaceAll("[ ()-]", "").matches("\\+?[0-9]{7,15}"))
            throw new IllegalArgumentException(label + " must contain 7 to 15 digits.");
        return value;
    }
}
