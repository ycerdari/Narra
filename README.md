<div align="center">

# Narra

### Human Resources and Payroll Management

A desktop business application designed for Philippine organizations.

[![Java](https://img.shields.io/badge/Java-25-174D38?style=flat-square)](https://openjdk.org/)
[![JavaFX](https://img.shields.io/badge/JavaFX-25-174D38?style=flat-square)](https://openjfx.io/)
[![MariaDB](https://img.shields.io/badge/MariaDB-13.1-174D38?style=flat-square)](https://mariadb.org/)
[![Maven](https://img.shields.io/badge/Build-Maven-174D38?style=flat-square)](https://maven.apache.org/)
![Version](https://img.shields.io/badge/Version-1.0.0-174D38?style=flat-square)
![Platform](https://img.shields.io/badge/Windows-x64-174D38?style=flat-square)

[Windows releases](https://github.com/ycerdari/Narra/releases) · [Release notes](CHANGELOG.md) · [Security](SECURITY.md) · [License](LICENSE.md)

</div>

## Getting started

[Windows setup and verification checklist](qa/STEP-22.md) · [Build status](https://github.com/ycerdari/Narra/actions?query=branch%3Arelease%2F1.0.0)

Narra brings employee records, attendance and payroll preparation into a single Windows workspace. Open **Today** to review incomplete records, **People** to update a 201 file or **Reports** to export a directory.

> **Evaluation only.** Use fictional records on one trusted laptop. Native Windows installation is pending verification.

1. Download **Narra-1.0.0-Setup-x64.exe** and its SHA-256 file from the release assets. The installer is unsigned.
2. Prepare local MariaDB and Flyway using the guide below. The installer includes Java and JavaFX. It does not install the database or run migrations.
3. For an existing V6 pilot, back up the database and preserve the Windows profile and pilot.key before running **Upgrade-Narra.cmd**. Skip migration if V7 is already successful.
4. Run the installer under the same Windows account and open **Start → Narra**.

## Laptop pilot

### Windows appearance

Launch from Narra.cmd or the updated installer. The opening scene uses the original landscape with a short animated meter. The canopy is transparent in the app and Windows package. Settings → Reduce motion disables the launch sequence and the fades used for pages, tabs, task details and dialogs. The password visibility button is off by default. Existing usernames and credentials still work. Use **-Dnarra.nativeTitleBar=true** as a JVM option to opt out of the Windows extended header.


Use branch **release/1.0.0** for the local MariaDB application.
The earlier [feature/desktop-shell](https://github.com/ycerdari/Narra/tree/feature/desktop-shell)
branch remains a separate, password-free demonstration that resets on exit.

**Use fictional records only.** This pilot assumes one trusted Windows operator.
Someone with direct database or laptop access can bypass desktop controls.
Keep the existing EmployAPP database separate. No script should target `hrdb`.
This branch contains source and Windows launch scripts. It requires a JDK and MariaDB.

### Steps 16–20 on a laptop already running Step 15

1. Close Narra. In DBeaver, back up **narra_dev** to a new file outside the project.
   Verify the dump and preserve your Windows profile and pilot.key before proceeding. Keep your pre-upgrade backup.
2. In IntelliJ choose **Git → Fetch**. Open the branch menu, expand **Remote Branches →
   origin**, select **release/1.0.0** and choose **Checkout**.
3. Double-click **Upgrade-Narra.cmd** from this branch. Check the local database and
   Flyway output. Continue only with V1–V6 successful and V7 pending. Choose N on
   unexpected output. The script runs Flyway migrate and validate and launches Narra.
   Do not run first administrator setup or load the example records again.
4. Sign in as your existing administrator. Use **Narra.cmd** on later starts.
   A database-wide SELECT/INSERT/UPDATE grant already covers the new tables.
   For table-level access, check SELECT and INSERT on file_entries, SELECT and UPDATE
   on file_key_check and UPDATE on positions and departments. V6 also needs SELECT
   and INSERT on attendance_events, SELECT and UPDATE on attendance_revision,
   and SELECT, INSERT and UPDATE on clock_credentials. V7 needs SELECT, INSERT and UPDATE on payroll_slips. Full backup also requires SELECT on flyway_schema_history.
5. If upgrading fails, stop and inspect Flyway history before retrying. MariaDB DDL
   can commit partially. Restore the verified backup to a separate database for
   recovery checks. Do not run clean, reset the counter or overwrite applied SQL.

### Leave, payroll and analytics

Start from the Step 15 attendance branch with migrations 1–6 applied. Keep
the same Windows profile and original key. If still on Step 14, upgrade
through Step 15 first. Existing database connections and accounts carry over.

* In **Attendance → Leave** select an employee and date. Administrators grant
  calendar-year credits. HR can request vacation, sick, personal or unpaid days.
  Assign the whole range first. Rest days and holidays are skipped. Each workday
  is a separate approval and can be cancelled through another approval. Pending
  requests reserve credits. Keep reasons short and omit health details.
* In **Attendance → Payroll**, select a closed period and employee. Set the
  monthly basic salary in **Pay & IDs** first. Prepare each draft using the
  employer's monthly hours, OT multiplier, allowances and five deduction inputs.
  Another administrator opens and approves or rejects the draft. Approved
  payslips can be exported to PDF. Reopening supersedes the old closing ID.
  Reconcile external copies manually. Rejected slips can be prepared again.
* This fictional pilot converts monthly salary to an hourly basis and pays
  completed regular minutes, paid leave at assigned net shift length and approved
  overtime. Each earnings component rounds half up to centavos. No automatic
  holiday premiums, taxes, contribution tables, bank transfers or filings.
* **Reports → Analytics** groups by current department. Attendance rate uses
  present / (present + absent). Leave, missing punches and open shifts are excluded.

### Security, backup and recovery

The workspace signs out after 15 minutes of inactivity, discarding unsaved
edits. Save frequently. The supervised clock and running operations suspend
the timer. Use **Settings → Security and recovery** to create an encrypted
V7 archive. Verify it and keep independent backups of the Windows profile and
key. The pilot supports up to 64 MiB of generated SQL. Use DBeaver for larger
databases and keep pre-upgrade dumps. No custom database objects are included.

To rehearse a restore, recover SQL into a protected folder. When MariaDB is
unavailable, open **Narra Recovery** from Start on the original Windows account.
The recovery tool requires the original DPAPI key. In DBeaver create an empty
disposable database, select that database and run the recovered script there.
Compare counts, Flyway history, protected entries and payroll before relying on
the backup. Never run it against narra_dev. Protect or remove the plaintext copy.

### Windows package

After setup and migration, install the x64 pilot for the current Windows user.
The included JavaFX runtime needs neither IntelliJ nor an installed JDK to launch.
MariaDB, the NARRA_DB_* settings, Windows PowerShell and the original pilot.key
remain required. The installer is unsigned. It does not run Flyway or change
the database. Uninstall from Windows Settings with Narra closed. Keep user data
outside the program folder. For build instructions see packaging/build.sh.

### Attendance and timekeeping walkthrough

Use two HR administrator accounts for testing. HR officers can enter/import time,
submit requests and run reports. Reviewers have no attendance access.

1. Open **Attendance → Policies**. Review the effective date, grace, unpaid
   break handling, rounding and overtime approval. Import holidays as UTF-8 CSV
   with Date and Holiday columns (YYYY-MM-DD). Configure your own calendar.
2. In **Schedules → Shifts**, inspect the templates. In **Roster**, choose a
   fictional employee and **Assign rotation**. Start on a Monday and try
   Regular,Regular,Regular,Regular,Regular,Rest,Rest. The cycle repeats from
   the first date. Check overnight conflicts before assigning a department.
   Existing assignments retain their original template times.
3. In **Attendance → Daily** choose a completed work date and **Add entry**.
   Try 08:00, 12:00, 13:00 and 17:00 for eight hours. Overnight work belongs
   to the shift start date. Use Manila local times. The pilot supports one
   shift and one break per employee per work date.
4. For CSV input choose **Import CSV**, map the columns and validate. Download
   errors before importing valid days. Use one row per punch, for example
   `0023,2026-12-21 08:00,IN` under `ID,Timestamp,Punch`. Preserve leading
   zeros. Use IN, BREAK_OUT, BREAK_IN and OUT. Keep each field on one line.
5. For a supervised clock test assign today's shift, select the employee,
   choose **Set PIN** and **Launch kiosk**. Use the ID and private PIN for each
   punch. Check the six-second reset. **Exit kiosk** requires the signed-in
   administrator's password. This is an application window, not Windows lockdown.
6. Check **Calendar** and **Review**. Request a correction or overtime.
   Sign in as a different administrator to approve or reject in **Approvals**.
   Verify the original and decision in the audit trail. Review unassigned days
   and absences manually before closing. Resolve incomplete records first.
7. In **Periods** preview and close the range. In **Reports** check the DTR,
   CSV, PDF and Windows printing. Payroll summary export requires the exact
   locked range. It provides time totals only. A second administrator must
   approve reopening. Replace distributed files manually after re-closing.
8. In **Admin** create and verify an encrypted attendance snapshot. Verification
   replays event history without changing employee records. The snapshot excludes
   PIN credentials and cannot replace a complete database and key backup.
   Test full recovery by restoring a dump separately and comparing employee,
   attendance event and revision counts. Keep the live pilot untouched.

### File protection on Windows

Narra.cmd uses Windows PowerShell and DPAPI to create or open
`%LOCALAPPDATA%\Narra\pilot.key`. Keep the same Windows profile. Back up the
key file and a recoverable Windows profile separately from the database. A copy
of the file alone cannot unlock data on a different Windows account or machine.
Losing the profile or key can make protected records permanently unreadable.
The first protected write binds the database to this key. Do not regenerate it.
A portable recovery/export facility is outside this pilot.

Pay fields and document bytes use AES-GCM. Other fields, photos, document titles,
statuses and dates are ordinary database data. Keep titles free of private IDs.
The trusted desktop process and its children receive the key in their environment.
Do not print environment variables. Launch from Narra.cmd for protected operations.
Use only fictional data and trusted test documents, even for uploaded IDs.
Officers can read employee documents, so keep restricted documents out of that area.

### Windows acceptance checklist

- Use People → Hide list / Show list. Select a fictional person, scroll the 201
  File, edit Personal details and check the structured name before saving.
  After that, use Personal details for name changes. Try invalid dates and cancel
  a dirty form. Change, zoom, reposition, save and remove a portrait.
- Open Contacts. Test distinct and matching addresses, the primary contact and
  multiple alternate contacts. Try editing and archiving an alternate.
- In Career add previous employment and a qualification. Try a reversed date range.
  Use Edit to change an assignment, then check History by date, actor and action.
- Upload a trusted PDF, JPEG or PNG up to 5 MB. Verify Open, page navigation,
  Replace, previous versions and Archive. A due date within 30 days or in the past
  adds a Today reminder. Replacing or archiving the last due document clears it.
- Use Pay & IDs as administrator. Try a wrong password, then unlock and save
  fictional values. Verify the panel masks them again. Officers cannot unlock,
  and reviewers should see only the directory and on-screen report preview.
- In Settings add a department and a position. Newly created positions initially
  work across departments. Assign a department with Edit position. Verify that
  an assigned position cannot be disabled. Check both themes, close and reopen,
  verify saved details and test a backup restore in isolation.

### Verify the laptop pilot

1. As an administrator, open **Accounts** in the sidebar or **Settings → Manage accounts**.
   Type part of a username and combine role and status filters. **Clear filters** resets the list.
2. Choose **New account**. Enter a username, a role and two different passwords.
   Click **Create account**. Verify that the dialog stays open, the confirmation field
   highlights the mismatch and the other entries remain. Correct it and submit once.
   Check that the saved account is selected and that the creation appears under **Recent activity**.
3. Select another local account, adjust role or sign-in status, then choose **Apply access**
   and review the confirmation. Only administrators can manage other users.
   **Settings → Change password** changes your own password.
4. Check both themes. Test the same mismatch in **Change password**, then cancel.
   In People, a missing reason for a status change should keep the dialog open.

Accounts uses a virtualized list with local filtering over the current account snapshot.
**Refresh** reloads the directory. The detail pane shows up to 30 recent actions by
the selected account or changes to that account. Settings retains the global activity list.

### First run on Windows

1. In IntelliJ IDEA open your existing Narra project. Choose **Git → Fetch**.
   In the branch menu expand **Remote Branches → origin**, select
   **release/1.0.0** and choose **Checkout**. Reload the Maven project.
2. Start your local MariaDB service and check that **narra_dev** is available in DBeaver.
   Back up any existing development data before migrating. The original V1 file is unchanged.
3. Check the Windows variables below. A variable set only in an IntelliJ run
   configuration is unavailable to a file launched in Explorer. You can also start
   the scripts in a terminal where the variables are defined. Keep passwords outside Git.
4. In the project folder, double-click [Setup-Narra.cmd](Setup-Narra.cmd).
   Review Flyway's target and history. For a Step 10 database expect V1 to be
   applied and V2–V7 pending. Continue only if the local target and versions match.
   The script runs migrate and validate, generates a setup token for that process
   and launches JavaFX. If Flyway reports an error, address it before continuing.
   Do not run clean or edit applied migrations.
5. In Narra click **Set up first administrator**. Type a username, a new password
   of 15–256 characters and the temporary token shown in the setup window.
   The administrator form works only before any account exists. No default account
   or password is shipped. Do not share the token or a screenshot of that window.
6. In **Settings**, choose **Load example employees** for the eight fictional files
   used in the walkthrough. This is optional, works only in an empty pilot with
   its original counter and persists the examples. Alternatively choose **People →
   New employee** to start at 0001.
7. Quit after setup. On subsequent starts double-click [Narra.cmd](Narra.cmd)
   for access to the protected file key.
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

All roles can change their own password. A role or account change invalidates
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

Production security review, portable key recovery, shared services, statutory payroll rules,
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

For encrypted integration checks set NARRA_FILE_KEY to a disposable Base64-encoded 32-byte random test key in the test process only. Never reuse the laptop key.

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

The suite migrates a populated V4 fixture through V7, validates a repeat migration and tests authorization, simultaneous hires, a simulated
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

All rights reserved. See the [evaluation terms](LICENSE.md) and [third-party notices](THIRD-PARTY-NOTICES.md).
