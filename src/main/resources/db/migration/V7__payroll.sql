-- A re-closed period has a different CLOSE event. Earlier slips stay in history.
CREATE TABLE payroll_slips (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    closing BIGINT NOT NULL,
    employee_code VARCHAR(48) NOT NULL,
    prepared_by BIGINT NOT NULL,
    reviewed_by BIGINT NULL,
    review_note VARCHAR(240),
    status VARCHAR(12) NOT NULL DEFAULT 'Draft',
    payload BLOB NOT NULL,
    prepared_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    reviewed_at DATETIME,
    FOREIGN KEY(closing) REFERENCES attendance_events(id),
    FOREIGN KEY(employee_code) REFERENCES employees(code),
    FOREIGN KEY(prepared_by) REFERENCES users(id),
    FOREIGN KEY(reviewed_by) REFERENCES users(id),
    INDEX ix_slip(closing,employee_code)
) ENGINE=InnoDB;
