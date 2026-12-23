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

## Development Status

Narra is currently in its foundational development stage.

The development environment, database connectivity, and
initial database migration have been established. The current
desktop interface is a JavaFX development prototype.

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
- MariaDB Server
- Flyway Community CLI
- Git

### Clone the Repository

```bash
git clone https://github.com/ycerdari/Narra-Business-App.git
cd Narra-Business-App
```

### Database Configuration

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
- [ ] Visual design system
- [ ] Desktop application shell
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