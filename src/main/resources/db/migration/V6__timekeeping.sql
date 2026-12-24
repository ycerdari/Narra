-- Serialize attendance writes, including imports and period close, across sessions.
CREATE TABLE attendance_revision (
 id TINYINT PRIMARY KEY, revision BIGINT NOT NULL
) ENGINE=InnoDB;
INSERT INTO attendance_revision VALUES(1,0);
CREATE TABLE attendance_events (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 event_kind VARCHAR(24) NOT NULL,
 employee_code VARCHAR(48),
 work_day DATE NOT NULL,
 details TEXT NOT NULL,
 actor_id BIGINT NOT NULL,
 recorded DATETIME DEFAULT CURRENT_TIMESTAMP,
 FOREIGN KEY(actor_id) REFERENCES users(id),
 FOREIGN KEY(employee_code) REFERENCES employees(code),
 INDEX ix_day(work_day,employee_code)
) ENGINE=InnoDB;
CREATE TABLE clock_credentials (
 employee_code VARCHAR(48) PRIMARY KEY,
 salt BINARY(16) NOT NULL,
 verifier BINARY(32) NOT NULL,
 failures INT NOT NULL DEFAULT 0,
 blocked_until DATETIME,
 FOREIGN KEY(employee_code) REFERENCES employees(code)
) ENGINE=InnoDB;
