CREATE TABLE roles (
    role_code VARCHAR(12) PRIMARY KEY
) ENGINE=InnoDB;
INSERT INTO roles VALUES ('ADMIN'), ('OFFICER'), ('REVIEWER');

CREATE TABLE users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(48) NOT NULL UNIQUE,
    salt BINARY(16) NOT NULL,
    password_hash BINARY(32) NOT NULL,
    iterations INT NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    revision BIGINT NOT NULL DEFAULT 1,
    failed_attempts INT NOT NULL DEFAULT 0,
    blocked_until DATETIME NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

-- The pilot assigns one role per local account.
CREATE TABLE user_roles (
    user_id BIGINT PRIMARY KEY,
    role_code VARCHAR(12) NOT NULL,
    FOREIGN KEY (user_id) REFERENCES users(id),
    FOREIGN KEY (role_code) REFERENCES roles(role_code)
) ENGINE=InnoDB;

CREATE TABLE audit_events (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    actor_id BIGINT NULL,
    event_name VARCHAR(64) NOT NULL,
    subject_code VARCHAR(64) NULL,
    outcome VARCHAR(12) NOT NULL,
    occurred_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    FOREIGN KEY (actor_id) REFERENCES users(id)
) ENGINE=InnoDB;
