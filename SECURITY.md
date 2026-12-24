# Security policy

Narra 1.0.0 is a single-operator evaluation build. Use fictional information only. Anyone with control of the Windows profile or database may bypass application controls.

## Report privately

Use **Security → Report a vulnerability** on GitHub when available. Otherwise request a private contact channel from [the maintainer](https://github.com/ycerdari) without publishing technical details. Include the version, Windows build, affected screen, impact and minimal steps with fictional data. Never attach keys, tokens, database dumps, passwords or employee files.

## Keep local data private

- Use separate migration and application accounts. Keep MariaDB on loopback.
- Protect the original Windows profile and pilot.key separately from SQL backups. Test recovery in an isolated schema before upgrading.
- Treat exported documents as sensitive. If a credential is exposed, revoke or rotate it promptly.
- Compare the installer with the release SHA-256 before opening. A checksum detects changed bytes. This installer is unsigned.
