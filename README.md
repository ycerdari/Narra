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

## Step 11 · Desktop shell

The shell opens a fictional Luntian Studio workspace with eight employees.
Use **sample data only**. The demo runs locally without credentials or a database
connection. Quitting or resetting the workspace discards records and history.
Only theme and row density are saved in the current user's Java Preferences.
Files you export or print remain wherever you save them.

### Run the branch in IntelliJ IDEA on Windows

1. Open the existing Narra project. Choose **Git → Fetch**. Open the branch
   menu, expand **Remote Branches → origin**, select **feature/desktop-shell**
   and choose **Checkout**. If you already have that branch, switch to it and
   update it first.
2. Open **View → Tool Windows → Maven** and reload the Maven project.
   Use a JDK that supports Java 25. Maven downloads dependencies on the first run.
3. Under **Narra-Business-App → Plugins → javafx**, double-click **javafx:run**.
   You can also run the main method in `Launcher.java`. Remove any old run
   configuration that still references `HelloApplication`.
4. Click **Open demo workspace**. Under **Today**, select **Mara Santos**
   and click **Open 201 file → Edit**. Enter a fictional contact and number.
   Choose **Save changes**. The queue should fall from three tasks to two.
   Click **View history** to check the event without exposing the contact details.

### Explore the desktop

- **Today** shows missing details and recent changes. Drag the divider or use
  **Details** to hide or show the preview.
- **People** supports search, filters, sorting, new files, edits, deactivation
  and reactivation. Narrow windows show one pane at a time. Use **Employees**
  to return to the list. The next ID is a demo sequence, starting at 0031.
- **Reports** shows a filtered, sortable directory. CSV and print use the displayed
  order and only ID, name, department and status. For PDF, choose a PDF printer
  in your system print dialog. A printer is optional.
- **Settings** offers Light, Dark and System appearance, compact rows and
  a sample reset. **Hide** conceals the workspace. Anyone can resume without
  a password. There is no authentication or access enforcement in this shell.

The top search button and Enter open People with an active-record filter.
Ctrl+K focuses search and Ctrl+S saves the open editor. On supported Windows
systems the shell uses JavaFX's extended title bar. Set the JVM option
`-Dnarra.nativeTitleBar=true` to use the standard title bar instead.

### Edit the interface in Scene Builder

Under `src/main/resources/io/github/ycerdari/narra/`, right-click a layout
in IntelliJ and choose **Open in Scene Builder**. Edit the included layouts
individually. Keep controller names, action bindings and `fx:id` values intact.

| File | What it controls |
|---|---|
| [shell/main-view.fxml](src/main/resources/io/github/ycerdari/narra/shell/main-view.fxml) | Title area, navigation rail, pages and status bar |
| [shell/welcome-view.fxml](src/main/resources/io/github/ycerdari/narra/shell/welcome-view.fxml) | Welcome and resume |
| [shell/today-view.fxml](src/main/resources/io/github/ycerdari/narra/shell/today-view.fxml) | Review queue and preview |
| [people/employee-view.fxml](src/main/resources/io/github/ycerdari/narra/people/employee-view.fxml) | Employee list and 201 file |
| [people/edit-view.fxml](src/main/resources/io/github/ycerdari/narra/people/edit-view.fxml) | New file and edit form |
| [shell/reports-view.fxml](src/main/resources/io/github/ycerdari/narra/shell/reports-view.fxml) | Directory report |
| [shell/settings-view.fxml](src/main/resources/io/github/ycerdari/narra/shell/settings-view.fxml) | Appearance and sample controls |

The Jade palette lives in `styles/light.css` and `styles/dark.css`.
Shared spacing and control styles live in `styles/base.css`.
The Canopy mark and Heartwood lettering come from the approved identity
artwork. The controllers populate photos, the skyline, icons, rows and record
fields at runtime. The Scene Builder canvas shows only the layout.

### What remains

The existing JDBC connectivity check and V1 migration are separate from
the demo. Authentication, shared access, a durable 201 file, production ID
allocation, private pay and ID fields, audit storage and payroll remain future
work. The Pay & IDs tab contains no protected data.

## Planned Features

### Employee Management

- Employee Masterfile (201)
- Automated employee identification
- Personal and employment information
- Government identification records
- Emergency contacts
- Employment history
- Employee documents
- Employee archiving

### Organization Management

- Departments and divisions
- Job positions
- Employment classifications
- Organizational structure

### Time and Attendance

- Daily time records
- Work schedules
- Attendance monitoring
- Overtime management
- Leave applications and balances
- Holiday management

### Payroll Management

- Payroll computation
- Salary adjustments
- Allowances and deductions
- SSS contributions
- PhilHealth contributions
- Pag-IBIG contributions
- Withholding tax
- Thirteenth-month pay
- Payslip generation

### Reports and Administration

- Employee reports
- Payroll registers
- Attendance reports
- Role-based access control
- Activity and audit logs
- Backup and recovery
- Application settings

### Desktop Experience

- Windows-oriented interface
- Light and dark themes
- Resizable layouts
- Search, sorting, and filtering
- Form validation
- Unsaved changes protection

## Technology Stack

| Component | Technology |
|---|---|
| Programming language | Java |
| Compilation target | Java 25 |
| Development JDK | OpenJDK 27 |
| Desktop framework | JavaFX 25.0.2 |
| Interface layout | FXML |
| Styling | JavaFX CSS |
| Build automation | Apache Maven |
| Database | MariaDB 13.1.2 |
| Database connectivity | MariaDB Connector/J 3.5.7 |
| Database migrations | Flyway Community 13.15.0 |
| Testing framework | JUnit 5 |

## Development Tools

- IntelliJ IDEA
- Gluon Scene Builder
- DBeaver
- Git
- GitHub

## Getting Started

### Prerequisites

- JDK supporting Java 25 compilation
- Git
- MariaDB Server and Flyway Community CLI only for separate database development

### Clone the Repository

```bash
git clone https://github.com/ycerdari/Narra-Business-App.git
cd Narra-Business-App
git switch feature/desktop-shell
```

### Database configuration for database development only

Create a local development database.

```sql
CREATE DATABASE IF NOT EXISTS narra_dev
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;
```

Configure separate local accounts for application operations
and database migrations.

The database connectivity test uses the following
environment variables.

| Variable | Description |
|---|---|
| NARRA_DB_URL | MariaDB JDBC connection URL |
| NARRA_DB_USER | Application database username |
| NARRA_DB_PASSWORD | Application database password |

Example connection URL:

```text
jdbc:mariadb://localhost:3306/narra_dev
```

Keep all credentials outside the repository.

### Database Migrations

Versioned SQL migrations are located in:

```text
src/main/resources/db/migration/
```

Configure the Flyway CLI using the following environment
variables before executing migrations.

- FLYWAY_URL
- FLYWAY_USER
- FLYWAY_PASSWORD
- FLYWAY_LOCATIONS

Set the migration location to:

```text
filesystem:src/main/resources/db/migration
```

Run the following commands from the project root with
Flyway available on the system PATH.

```bash
flyway info
flyway migrate
flyway validate
```

### Build

Using the Maven Wrapper on Windows:

```powershell
.\mvnw.cmd clean test
```

To run the JavaFX walkthrough as well, use a graphical desktop. The test
opens its own stage, handles the discard prompt and closes the stage.

```powershell
.\mvnw.cmd "-Dnarra.uiTests=true" clean verify
```

### Run

```powershell
.\mvnw.cmd javafx:run
```

## Development Roadmap

- [x] JavaFX project initialization
- [x] Scene Builder integration
- [x] MariaDB development environment
- [x] JDBC connectivity
- [x] Database migration management
- [ ] Application architecture
- [x] Visual design system
- [x] Desktop application shell with sample data
- [ ] Authentication and authorization
- [ ] Employee Masterfile
- [ ] Organization management
- [ ] Attendance and leave management
- [ ] Payroll processing
- [ ] Reports and analytics
- [ ] Backup and recovery
- [ ] Windows installer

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
