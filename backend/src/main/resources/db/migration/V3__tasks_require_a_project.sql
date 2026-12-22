-- The owner of a task is the owner of its project: without a project nobody could see it.
DELETE FROM tasks WHERE project_id IS NULL;

ALTER TABLE tasks ALTER COLUMN project_id SET NOT NULL;
