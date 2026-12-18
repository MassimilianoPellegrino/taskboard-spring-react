-- Every project belongs to a user. The table may already contain projects,
-- and a NOT NULL column cannot be added to rows that have no value for it: three steps.

-- 1. Add the column, still nullable.
ALTER TABLE projects ADD COLUMN owner_id BIGINT;

-- 2. Fill it. No real user exists yet (the users table was created by V2), so the old projects
--    go to a "legacy" account, created only if there is something to give it.
--    Its password_hash is not a BCrypt hash: nobody can ever log in as legacy.
--    An admin can later move the projects to their real owners.
INSERT INTO users (username, password_hash, role)
SELECT 'legacy', '!no-login!', 'USER'
WHERE EXISTS (SELECT 1 FROM projects);

UPDATE projects
SET owner_id = (SELECT id FROM users WHERE username = 'legacy')
WHERE owner_id IS NULL;

-- 3. Only now the rule can be enforced.
ALTER TABLE projects ALTER COLUMN owner_id SET NOT NULL;
ALTER TABLE projects ADD CONSTRAINT fk_projects_owner FOREIGN KEY (owner_id) REFERENCES users (id);

-- Every list of projects filters by owner: the index makes it fast.
CREATE INDEX idx_projects_owner_id ON projects (owner_id);
