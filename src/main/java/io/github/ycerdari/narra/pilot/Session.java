package io.github.ycerdari.narra.pilot;
import io.github.ycerdari.narra.domain.Entry;

import io.github.ycerdari.narra.domain.Draft;
import io.github.ycerdari.narra.domain.Employee;
import io.github.ycerdari.narra.domain.Workspace;
import io.github.ycerdari.narra.domain.Workspace.Role;

import java.util.List;

/** The UI uses this boundary for local operations. A shared client can implement it through an API. */
public interface Session extends AutoCloseable {
    record Change(Workspace workspace, Employee saved) {}
    record DirectoryRow(String code, String name, String department, String status) {}
    enum Output { CSV, PDF, PRINT }

    String username();
    Role role();
    Workspace load();
    Workspace store(Employee person, Entry entry, byte[] attachment, String passphrase);
    Entry pay(String code,String passphrase);
    byte[] document(Entry entry);
    Workspace photo(Employee person,byte[] png);
    Workspace organize(boolean department,String original,String name,String unit,boolean enabled);
    Change save(Employee original, Draft draft);
    Change changeStatus(Employee original, String reason);
    Workspace addOption(boolean department, String name);
    List<String> accountHistory(String username);
    Workspace createAccount(String user, String password, Role role);
    Workspace updateAccount(String user, Role role, boolean enabled);
    void changePassword(String current, String replacement);
    Workspace loadExamples();
    List<DirectoryRow> directory(List<String> codes, Output output);
    @Override void close();
}
