CREATE TABLE file_entries (
 employee_id BIGINT NOT NULL,
 kind VARCHAR(24) NOT NULL,
 slot CHAR(36) NOT NULL,
 edition INT NOT NULL,
 summary TEXT NOT NULL,
 expires DATE NULL,
 archived BOOLEAN NOT NULL,
 payload MEDIUMBLOB NULL,
 author BIGINT NOT NULL,
 recorded DATETIME DEFAULT CURRENT_TIMESTAMP,
 PRIMARY KEY(employee_id,kind,slot,edition),
 FOREIGN KEY(employee_id) REFERENCES employees(id),
 FOREIGN KEY(author) REFERENCES users(id)
) ENGINE=InnoDB;
ALTER TABLE positions ADD COLUMN department_id BIGINT NULL,
 ADD COLUMN enabled BOOLEAN NOT NULL DEFAULT TRUE,
 ADD FOREIGN KEY(department_id) REFERENCES departments(id);
ALTER TABLE employment_history ADD COLUMN assignment_label VARCHAR(200);
UPDATE employment_history h JOIN departments d ON d.id=h.department_id
 LEFT JOIN positions p ON p.id=h.position_id
 SET h.assignment_label=CONCAT_WS(' / ',d.name,p.name);
ALTER TABLE employees ADD COLUMN portrait_png MEDIUMBLOB NULL;
CREATE TABLE file_key_check (
 id TINYINT PRIMARY KEY,
 marker VARBINARY(96) NULL
) ENGINE=InnoDB;
INSERT INTO file_key_check(id) VALUES(1);
