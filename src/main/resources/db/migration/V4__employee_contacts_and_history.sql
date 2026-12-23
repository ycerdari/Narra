CREATE TABLE emergency_contacts (
    employee_id BIGINT PRIMARY KEY,
    contact_name VARCHAR(120) NOT NULL,
    relationship VARCHAR(60) NULL,
    phone VARCHAR(32) NOT NULL,
    FOREIGN KEY (employee_id) REFERENCES employees(id)
) ENGINE=InnoDB;

CREATE TABLE employment_history (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    employee_id BIGINT NOT NULL,
    actor_id BIGINT NOT NULL,
    description VARCHAR(64) NOT NULL,
    effective_date DATE NOT NULL,
    reason VARCHAR(160) NULL,
    department_id BIGINT NOT NULL,
    position_id BIGINT NULL,
    occurred_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    FOREIGN KEY (employee_id) REFERENCES employees(id),
    FOREIGN KEY (actor_id) REFERENCES users(id),
    FOREIGN KEY (department_id) REFERENCES departments(id),
    FOREIGN KEY (position_id) REFERENCES positions(id)
) ENGINE=InnoDB;
