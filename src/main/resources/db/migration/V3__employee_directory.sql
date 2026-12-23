CREATE TABLE departments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(80) NOT NULL UNIQUE
) ENGINE=InnoDB;
CREATE TABLE positions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL UNIQUE
) ENGINE=InnoDB;
INSERT INTO departments(name) VALUES ('Design'), ('Technology'), ('Marketing'), ('Product'),
    ('People'), ('Finance'), ('Operations');
INSERT INTO positions(name) VALUES ('Product Designer'), ('Marketing Specialist'),
    ('Product Manager'), ('HR Specialist'), ('Finance Analyst'), ('Operations Associate'), ('IT Support Engineer');

CREATE TABLE id_counters (
    series VARCHAR(24) PRIMARY KEY,
    last_code VARCHAR(48) NOT NULL
) ENGINE=InnoDB;
INSERT INTO id_counters VALUES ('employee','0000');

CREATE TABLE employees (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(48) NOT NULL,
    full_name VARCHAR(120) NOT NULL,
    department_id BIGINT NOT NULL,
    position_id BIGINT NULL,
    email VARCHAR(180) NULL,
    mobile VARCHAR(32) NULL,
    civil_status VARCHAR(32) NULL,
    employment_type VARCHAR(32) NULL,
    start_date DATE NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    inactive_date DATE NULL,
    inactive_reason VARCHAR(160) NULL,
    sample_portrait TINYINT NULL,
    revision BIGINT NOT NULL DEFAULT 1,
    created_by BIGINT NOT NULL,
    updated_by BIGINT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uq_employee_code (code),
    UNIQUE KEY uq_employee_email (email),
    INDEX ix_employee_name (full_name),
    FOREIGN KEY (department_id) REFERENCES departments(id),
    FOREIGN KEY (position_id) REFERENCES positions(id),
    FOREIGN KEY (created_by) REFERENCES users(id),
    FOREIGN KEY (updated_by) REFERENCES users(id)
) ENGINE=InnoDB;
