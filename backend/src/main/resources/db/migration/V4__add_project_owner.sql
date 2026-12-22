-- The table may already contain projects, so the column becomes NOT NULL only after it is filled.
ALTER TABLE projects ADD COLUMN owner_id BIGINT;

-- The old projects go to a "legacy" account, created only if there are any.
-- Its password_hash is not a BCrypt hash, so nobody can log in with it.
INSERT INTO users (username, password_hash, role)
SELECT 'legacy', '!no-login!', 'USER'
WHERE EXISTS (SELECT 1 FROM projects);

UPDATE projects
SET owner_id = (SELECT id FROM users WHERE username = 'legacy')
WHERE owner_id IS NULL;

ALTER TABLE projects ALTER COLUMN owner_id SET NOT NULL;
ALTER TABLE projects ADD CONSTRAINT fk_projects_owner FOREIGN KEY (owner_id) REFERENCES users (id);

CREATE INDEX idx_projects_owner_id ON projects (owner_id);
