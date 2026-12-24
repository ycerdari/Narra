package io.github.ycerdari.narra.pilot;

import io.github.ycerdari.narra.domain.*;
import io.github.ycerdari.narra.domain.Workspace.*;
import io.github.ycerdari.narra.pilot.Session.Change;
import java.sql.*;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

import static io.github.ycerdari.narra.pilot.Database.*;

final class Directory {
    private final IdGenerator counter = new SmartCounter();
    private final long actor;
    private final Role access;

    Directory(long actor, Role access) {
        this.actor = actor;
        this.access = access;
    }

    private static final String PUBLIC = """
            SELECT e.code,e.revision,e.full_name,COALESCE(p.name,''),d.name,e.active,COALESCE(e.sample_portrait,-1)
            """;
    private static final String JOINS = """
             FROM employees e JOIN departments d ON d.id=e.department_id LEFT JOIN positions p ON p.id=e.position_id
            """;

    private static String text(ResultSet row, int index) throws SQLException {
        String value = row.getString(index);
        return value == null ? "" : value;
    }

    Workspace read(Connection c) throws SQLException {
        boolean restricted = access == Role.REVIEWER;
        String sql = restricted ? PUBLIC + JOINS + " WHERE e.active=1" :
                PUBLIC + ", e.email,x.contact_name,x.relationship,x.phone,e.mobile,e.civil_status,e.employment_type,"
                + "e.start_date,e.inactive_date,e.inactive_reason,e.portrait_png" + JOINS
                + " LEFT JOIN emergency_contacts x ON x.employee_id=e.id";
        List<Employee> people = query(c, sql + " ORDER BY e.id", r -> new Employee(
                r.getString(1), r.getLong(2), r.getString(3), r.getString(4), r.getString(5),
                restricted ? "" : text(r,8), restricted ? "" : text(r,9), restricted ? "" : text(r,10),
                restricted ? "" : text(r,11), r.getBoolean(6), restricted ? "" : text(r,12),
                restricted ? "" : text(r,13), restricted ? "" : text(r,14),
                restricted ? null : r.getObject(15, LocalDate.class), restricted ? null : r.getObject(16, LocalDate.class),
                restricted ? "" : text(r,17), r.getInt(7),restricted||r.getBytes(18)==null?"":java.util.Base64.getEncoder().encodeToString(r.getBytes(18))));
        var departments = query(c, "SELECT name FROM departments ORDER BY name", r -> r.getString(1));
        List<String> positions = restricted ? List.of() : query(c, "SELECT name FROM positions WHERE enabled=1 ORDER BY name", r -> r.getString(1));
        List<Event> history = restricted ? List.of() : query(c, """
                SELECT e.code,h.description,DATE_FORMAT(h.occurred_at,'%Y-%m-%d %H:%i'),u.username,
                       CONCAT_WS(' · ',h.assignment_label,h.reason,h.effective_date)
                FROM employment_history h JOIN employees e ON h.employee_id=e.id JOIN users u ON u.id=h.actor_id
                JOIN departments d ON d.id=h.department_id LEFT JOIN positions p ON p.id=h.position_id ORDER BY h.id DESC
                """, r -> new Event(r.getString(1),r.getString(2),r.getString(3),r.getString(4),r.getString(5)));
        List<Account> accounts = access != Role.ADMIN ? List.of() : query(c, """
                SELECT u.username,ur.role_code,u.enabled FROM users u JOIN user_roles ur ON u.id=ur.user_id ORDER BY u.username
                """, r -> new Account(r.getString(1), Role.valueOf(r.getString(2)), r.getBoolean(3)));
        List<String> audit = access != Role.ADMIN ? List.of() : query(c, """
                SELECT CONCAT_WS('   ·   ',DATE_FORMAT(a.occurred_at,'%Y-%m-%d %H:%i'), COALESCE(u.username,'Unknown'),
                    a.event_name,a.subject_code,a.outcome)
                FROM audit_events a LEFT JOIN users u ON u.id=a.actor_id ORDER BY a.id DESC LIMIT 100
                """, r -> r.getString(1));
        String preview = restricted ? "" : counter.next(one(c,
                "SELECT last_code FROM id_counters WHERE series='employee'", r -> r.getString(1)));
        return new Workspace(people, history, departments, positions, preview, accounts, audit,
                restricted ? List.of() : query(c, """
                    SELECT e.code,f.kind,f.slot,f.edition,f.summary,f.expires,f.archived,u.username
                    FROM file_entries f JOIN employees e ON e.id=f.employee_id JOIN users u ON u.id=f.author
                    WHERE f.kind!='Pay' AND NOT EXISTS (SELECT 1 FROM file_entries z WHERE
                    z.employee_id=f.employee_id AND z.kind=f.kind AND z.slot=f.slot AND z.edition>f.edition)
                    ORDER BY f.recorded DESC,f.slot
                    """,r -> new Entry(r.getString(1),Entry.Kind.valueOf(r.getString(2)),r.getString(3),r.getInt(4),
                    List.of(r.getString(5).split("\t",-1)),r.getObject(6,LocalDate.class),r.getBoolean(7),r.getString(8))),
                restricted ? List.of() : query(c,"SELECT p.name,COALESCE(d.name,''),p.enabled FROM positions p LEFT JOIN departments d ON p.department_id=d.id ORDER BY p.name",
                    r->new Job(r.getString(1),r.getString(2),r.getBoolean(3))),
                restricted?new Attendance(0,List.of()):TimeLedger.read(c,one(c,"SELECT revision FROM attendance_revision WHERE id=1",r->r.getLong(1))));
    }

    private String allocate(Connection c) throws SQLException {
        String candidate = one(c, "SELECT last_code FROM id_counters WHERE series='employee' FOR UPDATE", r -> r.getString(1));
        for (int attempt = 0; attempt < 12; attempt++) {
            candidate = counter.next(candidate);
            if (query(c, "SELECT id FROM employees WHERE code=? FOR UPDATE", r -> r.getLong(1), candidate).isEmpty()) {
                update(c, "UPDATE id_counters SET last_code=? WHERE series='employee'", candidate);
                return candidate;
            }
        }
        throw new IllegalArgumentException("The ID counter is behind existing files. Ask an administrator to review it.");
    }

    void record(Connection c, String code, String event, String reason) throws SQLException {
        update(c, """
                INSERT INTO employment_history(employee_id,actor_id,description,effective_date,reason,department_id,position_id,assignment_label)
                    SELECT e.id,?,?,CURRENT_DATE,?,e.department_id,e.position_id,CONCAT_WS(' / ',d.name,p.name)
                    FROM employees e JOIN departments d ON e.department_id=d.id LEFT JOIN positions p ON e.position_id=p.id WHERE e.code=?
                """, actor, event, reason, code);
        audit(c, actor, event, code, true);
    }

    private static void checkUpdated(int changed) {
        if (changed != 1)
            throw new IllegalArgumentException("This file changed. Keep a note of your edits, cancel and refresh before comparing.");
    }

    Change save(Connection c, Employee previous, Draft draft) throws SQLException {
        String code = write(c, previous, draft, null);
        var data = read(c);
        return new Change(data, data.get(code));
    }

    private String write(Connection c, Employee previous, Draft d, Integer portrait) throws SQLException {
        Long dept = one(c, "SELECT id FROM departments WHERE name=?", r -> r.getLong(1), d.department());
        Long position = d.role().isEmpty() ? null : one(c, "SELECT id FROM positions WHERE name=? AND enabled=1 AND (department_id IS NULL OR department_id=?) FOR UPDATE", r -> r.getLong(1), d.role(),dept);
        if (!d.email().isBlank() && !query(c, "SELECT id FROM employees WHERE email=? AND code<>?",
                r -> r.getLong(1), d.email(), previous == null ? "" : previous.code()).isEmpty())
            throw new IllegalArgumentException("That work email is already registered. Check inactive files as well.");
        String code;
        String event;
        if (previous == null) {
            code = allocate(c);
            update(c, """
                    INSERT INTO employees(code,full_name,department_id,position_id,email,mobile,civil_status,employment_type,
                          start_date,created_by,updated_by,sample_portrait)
                    VALUES (?,?,?,?,NULLIF(?,''),NULLIF(?,''),NULLIF(?,''),NULLIF(?,''),?,?,?,?)
                    """, code,d.name(),dept,position,d.email(),d.mobile(),d.civilStatus(),d.type(),d.start(),actor,actor,portrait);
            event = "Created employee file";
        } else {
            code = previous.code();
            checkUpdated(update(c, """
                    UPDATE employees SET full_name=?,department_id=?,position_id=?,email=NULLIF(?,''),
                    mobile=NULLIF(?,''),civil_status=NULLIF(?,''),employment_type=NULLIF(?,''),start_date=?,
                    updated_by=?,revision=revision+1 WHERE code=? AND revision=? AND active=1
                    """, d.name(),dept,position,d.email(),d.mobile(),d.civilStatus(),d.type(),d.start(),
                    actor,code,previous.version()));
            event = previous.contact().isBlank() && !d.contact().isBlank() ? "Emergency contact added" : "Updated 201 file";
        }
        if(previous!=null&&!previous.role().equals(d.role())) event="Position changed";
        else if(previous!=null&&!previous.department().equals(d.department())) event="Department transferred";
        long id = one(c, "SELECT id FROM employees WHERE code=?", r -> r.getLong(1), code);
        if (!d.contact().isBlank()) {
            update(c, """
                    INSERT INTO emergency_contacts(employee_id,contact_name,relationship,phone) VALUES(?,?,?,?)
                    ON DUPLICATE KEY UPDATE contact_name=VALUES(contact_name),relationship=VALUES(relationship),phone=VALUES(phone)
                    """, id,d.contact(),d.relationship(),d.phone());
        } else if (previous != null && !previous.contact().isBlank()) {
            // Only an explicit removal needs DELETE. New files can have no contact.
            try {
                update(c, "DELETE FROM emergency_contacts WHERE employee_id=?", id);
            } catch (SQLException ex) {
                if (ex.getErrorCode() != 1142) throw ex;
                throw new IllegalStateException("The database account cannot remove an emergency contact. "
                        + "Keep the existing contact or ask your database administrator. No changes were saved.", ex);
            }
        }
        record(c, code, event, previous!=null && !previous.role().equals(d.role()) ?
                "Previous position: "+previous.role():previous!=null&&!previous.department().equals(d.department())?"Previous department: "+previous.department():null);
        return code;
    }

    Change status(Connection c, Employee employee, String rawReason) throws SQLException {
        String reason = Draft.required(rawReason, "Reason", 160);
        boolean archive = employee.active();
        checkUpdated(update(c, """
                UPDATE employees SET active=?,inactive_date=IF(?,CURRENT_DATE,NULL),inactive_reason=?,updated_by=?,
                      revision=revision+1 WHERE code=? AND revision=? AND active=?
                """, !archive, archive, archive ? reason : null, actor, employee.code(), employee.version(), archive));
        record(c, employee.code(), archive ? "Marked employee inactive" : "Reactivated employee", reason);
        var data = read(c);
        return new Change(data, data.get(employee.code()));
    }

    Workspace examples(Connection c) throws SQLException {
        String seed = one(c, "SELECT last_code FROM id_counters WHERE series='employee' FOR UPDATE", r -> r.getString(1));
        if (!seed.equals("0000") || !query(c, "SELECT id FROM employees LIMIT 1 FOR UPDATE", r -> r.getLong(1)).isEmpty())
            throw new IllegalArgumentException("Examples are available only in an empty directory with its original counter.");
        update(c, "UPDATE id_counters SET last_code='0022' WHERE series='employee'");
        String[][] examples = {
            {"Mara Santos", "Product Designer", "Design"}, {"Luis Reyes", "", "Technology"},
            {"Bea Cruz", "Marketing Specialist", "Marketing"}, {"Paolo Flores", "Product Manager", "Product"},
            {"Nina Garcia", "HR Specialist", "People"}, {"Javi Mendoza", "Finance Analyst", "Finance"},
            {"Andrea Lim", "Operations Associate", "Operations"}, {"Rafael Tan", "IT Support Engineer", "Technology"}
        };
        for (int i = 0; i < examples.length; i++) {
            String[] p = examples[i];
            String email = i == 4 ? "" : p[0].toLowerCase(Locale.ROOT).replace(" ", ".") + "@example.com";
            write(c, null, new Draft(p[0], p[1], p[2], email, i == 0 ? "" : "Sample Relative",
                    i == 0 ? "" : "Sibling", i == 0 ? "" : "0917 000 002" + i,
                    "", "", "Regular", LocalDate.of(2025, 1 + i, 15)), i);
        }
        return read(c);
    }
}
