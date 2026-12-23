package io.github.ycerdari.narra.demo;

public record Employee(String code, String name, String role, String department, String email,
                       String contact, String relationship, String phone, int portrait, boolean active) {
    public String initials() {
        String[] parts = name.split("\\s+");
        return (parts[0].substring(0, 1) + (parts.length > 1 ? parts[parts.length - 1].substring(0, 1) : "")).toUpperCase();
    }
}
