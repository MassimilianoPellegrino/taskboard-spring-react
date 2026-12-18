-- From now on every task belongs to a project: the owner of a task is the owner of its project.
-- A task without a project would have no owner, so nobody could see it: the existing ones are deleted.
DELETE FROM tasks WHERE project_id IS NULL;

ALTER TABLE tasks ALTER COLUMN project_id SET NOT NULL;
