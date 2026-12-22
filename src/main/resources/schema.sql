CREATE TABLE IF NOT EXISTS departments (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(120) NOT NULL,
  content VARCHAR(1500) NOT NULL,
  UNIQUE (name)
);
CREATE TABLE IF NOT EXISTS schedules (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  department_id BIGINT NOT NULL,
  doctor VARCHAR(80) NOT NULL,
  shift_on DATE NOT NULL,
  slot VARCHAR(80) NOT NULL,
  UNIQUE (doctor,shift_on,slot),
  FOREIGN KEY (department_id) REFERENCES departments(id)
);
CREATE TABLE IF NOT EXISTS appointments (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  schedule_id BIGINT NOT NULL,
  patient VARCHAR(80) NOT NULL,
  UNIQUE (schedule_id,patient),
  FOREIGN KEY (schedule_id) REFERENCES schedules(id)
);
CREATE TABLE IF NOT EXISTS registrations (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  appointment_id BIGINT NOT NULL,
  operator VARCHAR(80) NOT NULL,
  UNIQUE (appointment_id),
  FOREIGN KEY (appointment_id) REFERENCES appointments(id)
);
CREATE TABLE IF NOT EXISTS visits (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  registration_id BIGINT NOT NULL,
  content VARCHAR(1500) NOT NULL,
  UNIQUE (registration_id),
  FOREIGN KEY (registration_id) REFERENCES registrations(id)
);
CREATE TABLE IF NOT EXISTS admissions (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  visit_id BIGINT NOT NULL,
  ward VARCHAR(150) NOT NULL,
  admitted_on DATE NOT NULL,
  UNIQUE (visit_id),
  FOREIGN KEY (visit_id) REFERENCES visits(id)
);
