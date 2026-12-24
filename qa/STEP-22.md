# Step 22 · Laptop pilot verification

Tested Step 21 a2eb6be55bbe072a7fd1a46671d177b586c8bbec with fictional records on an isolated Linux host. No laptop data was accessed.

## Results

- 19 tests passed, zero skipped or failed. The packaged application JAR ran with JavaFX 25.0.2 under headless Monocle at 1366 × 768. Coverage includes authentication, employee records, timekeeping, payroll, password visibility, startup, transparent icon and reduced motion. Captured 66 images across both themes. Static images do not verify animation smoothness.
- MariaDB 11.8.9 and Flyway 13.15.0. V6 SQL backup restored to a second database with 16 matching table checksums. One migration applied to the original disposable V6 database. V7 validation passed, the employee survived, payroll_slips was readable and repeating migration applied zero changes. Separate V7 recovery matched 17 table checksums.
- Extracted the unsigned Windows x64 installer. The launcher, application and runtime matched the staged build. Both executables contain all seven icon sizes. SHA-256 for Narra-Step21-Setup-x64.exe is b1d461674431af6129bbc7394b04473b2407682f90e8e7b803de482c734f634f.
- Pending native Windows checks include setup and uninstall, Windows profile key access, Start menu launch, taskbar rendering, title bar controls, scaling and motion. The Flyway engine was exercised directly, without executing the Windows command files.

## Repeat the isolated rehearsal

Use an empty disposable narra_test on 127.0.0.1 with an explicit port. Set NARRA_TEST_URL, NARRA_TEST_USER and NARRA_TEST_PASSWORD as for the integration suite. Use JDK 25 with CP containing the Flyway core and MySQL extension, MariaDB JDBC and their runtime dependencies. From the project root in Bash run the following with a local client options file for this same test server and a fresh empty narra_verify.

```bash
set -e
java -cp "src/main/resources:$CP" qa/UpgradeCheck.java prepare
dump=$(mktemp)
mariadb-dump --defaults-file="$TEST_CNF" --single-transaction --no-tablespaces narra_test > "$dump"
test -s "$dump"
mariadb --defaults-file="$TEST_CNF" narra_verify < "$dump"
for t in $(mariadb --defaults-file="$TEST_CNF" -N narra_test -e 'SHOW TABLES'); do
  a=$(mariadb --defaults-file="$TEST_CNF" -N narra_test -e "CHECKSUM TABLE $t" | cut -f2)
  b=$(mariadb --defaults-file="$TEST_CNF" -N narra_verify -e "CHECKSUM TABLE $t" | cut -f2)
  test -n "$a" && test "$a" != NULL && test "$a" = "$b" || exit 1
done
java -cp "src/main/resources:$CP" qa/UpgradeCheck.java upgrade
```

## Windows handoff for an existing laptop pilot

1. Close Narra. In DBeaver expand **Narra – Migration**, then **narra_dev → Tables**. Right-click **flyway_schema_history**, choose **View Data** and inspect version and success. Stop for failed or unexpected versions.
2. Right-click **narra_dev → Tools → Dump database**. Include all tables and data. Choose the installed MariaDB client containing mariadb-dump.exe and use C:\Development\Narra-Backups as the output folder. Choose a fresh filename and click **Start**. Check completion, file size and a restore into a separate empty database before upgrading. Never restore over narra_dev for testing.
3. In File Explorer type %LOCALAPPDATA%\Narra into the address bar and click the Go arrow. Preserve pilot.key separately and retain a recoverable copy of the same Windows profile. Losing either can prevent access to encrypted data.
4. For V6 only, in IntelliJ choose **Git → Fetch**. Click the branch selector, expand **Remote Branches → origin**, select **feature/step-21-visuals → Checkout**. In File Explorer open the project folder and double-click **Upgrade-Narra.cmd**. Confirm the local narra_dev target, versions 1–6 successful and only 7 pending. Type Y only after checking the backup. Wait for validation and close the automatic launch. If V7 already succeeded skip this step. Setup-Narra.cmd is for first setup.
5. Double-click the verified installer under the original Windows profile. Follow the installer prompts. Open **Start → Narra** and use your existing username and password. Check both themes, the title bar, taskbar and reduced motion. If the upgrade fails, keep the backup and log, and stop before installing. Do not reset Flyway history.
