package io.github.ycerdari.narra.domain;

import java.time.LocalDate;
import java.util.Locale;

public record Employee(String code, long version, String name, String role, String department, String email,
                       String contact, String relationship, String phone, boolean active, String mobile,
                       String civilStatus, String type, LocalDate start, LocalDate inactiveDate, String inactiveReason, int portrait, String photo) {
    public String initials() {
        String[] parts = name.split("\\s+");
        return (parts[0].substring(0, 1) + (parts.length > 1 ? parts[parts.length - 1].substring(0, 1) : ""))
                .toUpperCase(Locale.ROOT);
    }

    public Draft draft() {
        return new Draft(name, role, department, email, contact, relationship, phone, mobile, civilStatus, type, start);
    }
}
