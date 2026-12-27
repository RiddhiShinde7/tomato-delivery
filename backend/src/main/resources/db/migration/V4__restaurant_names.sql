ALTER TABLE restaurants ADD COLUMN name VARCHAR(100) NULL;
UPDATE restaurants r JOIN users u ON u.id = r.id SET r.name = u.name;
ALTER TABLE restaurants MODIFY name VARCHAR(100) NOT NULL;
