-- V6: blood_type kolonlarını genişlet
-- VARCHAR(5) bazı değerler için yetersiz kalıyordu ("Unknown" gibi)

ALTER TABLE characters ALTER COLUMN blood_type TYPE VARCHAR(20);
ALTER TABLE staff      ALTER COLUMN blood_type TYPE VARCHAR(20);