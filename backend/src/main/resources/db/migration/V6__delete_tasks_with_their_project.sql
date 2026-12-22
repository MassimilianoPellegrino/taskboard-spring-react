-- Deleting a project deletes its tasks too. The database does it, in the same statement:
-- a task added at the same moment by another request cannot be left behind or block the delete.
ALTER TABLE tasks DROP CONSTRAINT tasks_project_id_fkey;
ALTER TABLE tasks ADD CONSTRAINT fk_tasks_project
    FOREIGN KEY (project_id) REFERENCES projects (id) ON DELETE CASCADE;
