<div align="center">

# Narra

### Human Resources and Payroll Management

A desktop business application designed for Philippine organizations.

[![Java](https://img.shields.io/badge/Java-25-174D38?style=flat-square)](https://openjdk.org/)
[![JavaFX](https://img.shields.io/badge/JavaFX-25-174D38?style=flat-square)](https://openjfx.io/)
[![MariaDB](https://img.shields.io/badge/MariaDB-13.1-174D38?style=flat-square)](https://mariadb.org/)
[![Maven](https://img.shields.io/badge/Build-Maven-174D38?style=flat-square)](https://maven.apache.org/)
![Status](https://img.shields.io/badge/Status-In%20Development-A47C39?style=flat-square)

</div>

---

## Overview

Narra is a Windows-first desktop application for managing
employee information, organizational records, attendance,
and payroll operations.

The project aims to provide a comfortable desktop experience
for human resources and administrative personnel, with an
emphasis on usability, data integrity, and maintainability.

## Laptop pilot

Use branch **develop** for the local MariaDB application.
The earlier [feature/desktop-shell](https://github.com/ycerdari/Narra-Business-App/tree/feature/desktop-shell)
branch remains a separate, password-free demonstration that resets on exit.

**Use fictional records only.** This pilot assumes one trusted Windows operator.
Someone with direct database or laptop access can bypass desktop controls.
Keep the existing EmployAPP database separate. No script should target `hrdb`.
This branch contains source and Windows launch scripts. It requires a JDK and MariaDB.

### Step 13 for an existing Step 12 laptop

The [desktop pilot integration](https://github.com/ycerdari/Narra-Business-App/pull/1)
includes the desktop shell, laptop pilot and account management changes.

1. Close Narra. In IntelliJ IDEA, choose **Git → Fetch**.
2. In the branch menu, check out **develop**. If there is no local copy, choose
   **Remote Branches → origin → develop → Checkout**.
3. With **develop** selected, choose **Git → Pull**, confirm **origin/develop**
   and click **Pull**. Preserve any local edits if prompted.
4. Double-click **Narra.cmd** and sign in with your existing account. The four
   migrations and database grants are unchanged. Skip **Setup-Narra.cmd**.

### Verify the laptop pilot

1. As an administrator, open **Accounts** in the sidebar or **Settings → Manage accounts**.
   Type part of a username and combine role and status filters. **Clear filters** resets the list.
2. Choose **New account**. Enter a username, a role and two different passphrases.
   Click **Create account**. Verify that the dialog stays open, the confirmation field
   highlights the mismatch and the other entries remain. Correct it and submit once.
   Check that the saved account is selected and that the creation appears under **Recent activity**.
3. Select another local account, adjust role or sign-in status, then choose **Apply access**
   and review the confirmation. Only administrators can manage other users.
   **Settings → Change passphrase** changes your own passphrase.
4. Check both themes. Test the same mismatch in **Change passphrase**, then cancel.
   In People, a missing reason for a status change should keep the dialog open.

Accounts uses a virtualized list with local filtering over the current account snapshot.
**Refresh** reloads the directory. The detail pane shows up to 30 recent actions by
the selected account or changes to that account. Settings retains the global activity list.

### First run on Windows

1. In IntelliJ IDEA open your existing Narra project. Choose **Git → Fetch**.
   In the branch menu expand **Remote Branches → origin**, select
   **develop** and choose **Checkout**. Reload the Maven project.
2. Start your local MariaDB service and check that **narra_dev** is available in DBeaver.
   Back up any existing development data before migrating. The original V1 file is unchanged.
3. Check the Windows variables below. A variable set only in an IntelliJ run
   configuration is unavailable to a file launched in Explorer. You can also start
   the scripts in a terminal where the variables are defined. Keep passwords outside Git.
4. In the project folder, double-click [Setup-Narra.cmd](Setup-Narra.cmd).
   Review Flyway's target and history. For a Step 10 database expect V1 to be
   applied and V2–V4 pending. Continue only if the local target and versions match.
   The script runs migrate and validate, generates a setup token for that process
   and launches JavaFX. If Flyway reports an error, address it before continuing.
   Do not run clean or edit applied migrations.
5. In Narra click **Set up first administrator**. Type a username, a new passphrase
   of 15–256 characters and the temporary token shown in the setup window.
   The administrator form works only before any account exists. No default account
   or password is shipped. Do not share the token or a screenshot of that window.
6. In **Settings**, choose **Load example employees** for the eight fictional files
   used in the walkthrough. This is optional, works only in an empty pilot with
   its original counter and persists the examples. Alternatively choose **People →
   New employee** to start at 0001.
7. Quit after setup. On subsequent starts double-click [Narra.cmd](Narra.cmd)
   or open **View → Tool Windows → Maven → Plugins → javafx → javafx:run**.
   The first build needs internet to resolve Maven dependencies. With these cached,
   use `.\mvnw.cmd -o javafx:run` for offline operation while MariaDB is running.

### Configuration

Narra uses the standard Windows title bar by default. The integrated title bar
requires a supported Windows system and the optional JavaFX VM flag
`-Djavafx.enablePreview=true`. No preview flag is needed to launch the pilot.

| Windows variable | Value or purpose |
|---|---|
| NARRA_DB_URL and FLYWAY_URL | Same local URL, e.g. `jdbc:mariadb://localhost:3306/narra_dev` |
| NARRA_DB_USER and NARRA_DB_PASSWORD | Local application account |
| FLYWAY_USER and FLYWAY_PASSWORD | Separate migration account, only for schema changes |
| NARRA_SETUP_TOKEN | Temporary value generated by Setup-Narra.cmd. For manual first setup only, use a random secret of at least 20 characters and remove it afterward. |

Flyway must be on PATH for the setup script. It reads migrations from
`src/main/resources/db/migration`. Check the app account grants separately.
The application needs SELECT on pilot tables, INSERT on users, user_roles,
departments, positions, employees, emergency_contacts, employment_history and
audit_events, UPDATE on users, user_roles, employees, emergency_contacts and
id_counters. Loading examples and saving files without contacts work with those
permissions. Only clearing an existing contact requires DELETE on emergency_contacts.
If that permission is absent, Narra keeps the original file and contact intact.
Keep migration, database administration and backup privileges separate. Rotate
previously exposed development credentials before use. Check any compatibility
warning against the installed MariaDB and Flyway versions.

### Try the workflow

- **Today** lists missing position, email and emergency contact tasks. Select Mara
  Santos (0023), click **Open 201 file → Edit**, enter a fictional name and number
  and save. Three tasks become two. **View history** shows the event without
  copying the name or number of the emergency contact. Quit, sign back in and
  verify the change remains.
- **People** lets you search, sort, filter and edit files. Drag the divider or
  use **Employees** to return to the list in a small window. The ID is tentative
  until a transaction commits. A clash or stale edit never silently overwrites
  a file. Note any pending edits, cancel and refresh to compare.
- **Reports** follows the table sort and filters. ID and name are fixed. Toggle
  department or status before saving CSV, exporting PDF or printing. For Excel
  import the CSV ID column as text to keep leading zeroes. Exports remain on disk.
- **Settings** controls Light, Dark or System appearance and compact rows.
  These preferences belong to the Windows user. **Lock** signs out and requires
  authentication. Unsaved changes prompt before leaving the editor. Five failed
  sign-ins temporarily block the account for five minutes.

| Access | Permitted actions |
|---|---|
| Read-only reviewer | Active directory and on-screen report preview only. No contacts, edit or export. |
| HR officer | Ordinary 201 files, tasks and history, directory export and print |
| HR administrator | Officer actions plus archive/reactivate with reason and date, create departments and positions, manage other accounts, load examples and inspect the last 100 audit events |

All roles can change their own passphrase. A role or account change invalidates
existing sessions at their next database operation. Activity records report export
authorization separately from whether the operating system completed a file save.
The local database is the source of truth. Use **Refresh** for other changes.

### Implementation map

- `domain` holds employee data, validation, task derivation and SmartCounter.
- `pilot/Session` defines the operations the desktop uses. `Pilot` authenticates
  and checks access, `Directory` persists records and history, and `Database`
  defines transactions. A later shared client can replace this implementation.
- `shell` and `people` control navigation, forms, settings, printing and reports.
  Long database and file operations are dispatched away from the JavaFX thread.
- V2 adds accounts and activity, V3 adds the organization, employees and counter,
  and V4 adds the primary emergency contact and employment history.

### Edit the interface in Scene Builder

Under `src/main/resources/io/github/ycerdari/narra/`, right-click a layout
in IntelliJ and choose **Open in Scene Builder**. Edit the included layouts
individually. Keep controller names, action bindings and `fx:id` values intact.

| File | What it controls |
|---|---|
| [shell/main-view.fxml](src/main/resources/io/github/ycerdari/narra/shell/main-view.fxml) | Title area, navigation rail, pages and status bar |
| [shell/welcome-view.fxml](src/main/resources/io/github/ycerdari/narra/shell/welcome-view.fxml) | Sign-in and administrator setup |
| [shell/today-view.fxml](src/main/resources/io/github/ycerdari/narra/shell/today-view.fxml) | Review queue and preview |
| [people/employee-view.fxml](src/main/resources/io/github/ycerdari/narra/people/employee-view.fxml) | Employee list and 201 file |
| [people/edit-view.fxml](src/main/resources/io/github/ycerdari/narra/people/edit-view.fxml) | New file and edit form |
| [shell/reports-view.fxml](src/main/resources/io/github/ycerdari/narra/shell/reports-view.fxml) | Directory report |
| [shell/accounts-view.fxml](src/main/resources/io/github/ycerdari/narra/shell/accounts-view.fxml) | Search, permissions and individual account activity |
| [shell/settings-view.fxml](src/main/resources/io/github/ycerdari/narra/shell/settings-view.fxml) | Appearance, account access and activity |

The Jade palette lives in `styles/light.css` and `styles/dark.css`.
Shared spacing and control styles live in `styles/base.css`.
The Canopy mark and Heartwood lettering come from the approved identity
artwork. The controllers populate photos, the skyline, icons, rows and record
fields at runtime. The Scene Builder canvas shows only the layout.

### Scope after the pilot

Private pay and government IDs remain unavailable. Separate permission review,
protected storage, shared services, time and leave, payroll calculations,
payslips, and a packaged Windows installer remain future work.

## Technology Stack

| Component | Technology |
|---|---|
| Programming language | Java |
| Compilation target | Java 25 |
| Development JDK | OpenJDK 27 (tested on JDK 25) |
| Desktop framework | JavaFX 25.0.2 |
| Interface layout | FXML |
| Styling | JavaFX CSS |
| Build automation | Apache Maven |
| Database | MariaDB 13.1.2 on the target laptop (integration tests on 11.8.9) |
| Database connectivity | MariaDB Connector/J 3.5.7 |
| Database migrations | Flyway Community 13.15.0 |
| PDF reports | Apache PDFBox 3.0.8 |
| Testing framework | JUnit 5 |

## Development Tools

- IntelliJ IDEA
- Gluon Scene Builder
- DBeaver
- Git
- GitHub

## Verification

Run unit tests with `.\mvnw.cmd clean verify`. They check the five original ID
examples, validation, CSV formatting and PDF pagination. Run the integration
suite only with a **fresh, disposable, empty** local database named `narra_test`
and its own test user. Set `NARRA_TEST_URL`, `NARRA_TEST_USER` and
`NARRA_TEST_PASSWORD`. The test user needs schema privileges including
TRIGGER on that test database. Tests refuse a nonempty database and leave
their synthetic data in place. The UI scenario needs a graphical desktop.

To test with the laptop's restricted application permissions, also set
`NARRA_TEST_APP_USER` and `NARRA_TEST_APP_PASSWORD` for a second test account
with only SELECT, INSERT and UPDATE on `narra_test`. The normal test account
still runs migrations and prepares fixtures. The UI test checks that a denied
removal leaves the contact and employee revision unchanged.

```powershell
.\mvnw.cmd "-Dnarra.integration=true" "-Dnarra.uiTests=true" clean verify
```

Add `"-Dnarra.largeDirectory=true"` to the UI test command to populate 998 extra synthetic accounts in the test database and check the directory at 1,000 accounts.

The suite runs Flyway twice, tests authorization, simultaneous hires, a simulated
write interruption, stale versions, archive/reactivation and persistence across
sessions. The optional JavaFX walkthrough exercises sign-in, contact editing,
unsaved changes, both themes, report filtering, locking and reviewer restrictions.

### Backup and recovery rehearsal

Use a dedicated backup account and keep the dump in a protected directory
outside the repository. Close Narra, export **narra_dev** in DBeaver with the
local MariaDB tools or use the following commands from Command Prompt. Replace
the account names and backup path. Use a new, empty **narra_restore_check**
database for the restore and a user with privileges only on that database.

```bat
mariadb-dump -u backup_user -p --single-transaction --no-tablespaces --result-file="D:\Backups\narra-pilot.sql" narra_dev
mariadb -u restore_user -p narra_restore_check < "D:\Backups\narra-pilot.sql"
```

Run this query against each schema in DBeaver. Compare both results and inspect
a known employee, their history and the next ID on the restored copy. Never
restore a rehearsal dump over the working database. Backups include account
hashes and contact data.

```sql
SELECT (SELECT COUNT(*) FROM employees) AS people,
       (SELECT COUNT(*) FROM emergency_contacts) AS contacts,
       (SELECT COUNT(*) FROM employment_history) AS changes_saved,
       (SELECT COUNT(*) FROM users) AS accounts,
       (SELECT COUNT(*) FROM audit_events) AS activity,
       (SELECT last_code FROM id_counters WHERE series = 'employee') AS last_id;
```

## Branching Strategy

| Branch | Purpose |
|---|---|
| main | Stable project milestones |
| develop | Active development |
| feature/* | Individual features |
| fix/* | Bug fixes |
| release/* | Release preparation |

## Privacy and Security

Narra is designed to handle sensitive employment information.

Development and demonstration environments should use
synthetic employee records.

Database credentials, personal documents, payroll exports,
and database backups must remain outside the repository.

## Author

**Cyril Walter M. Custodio**

GitHub: [@ycerdari](https://github.com/ycerdari)

## License

Copyright © 2026 Cyril Walter M. Custodio.

All rights reserved. No open-source license has been
granted at this stage.
