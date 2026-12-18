-- A project groups many tasks.
CREATE TABLE projects (
    id   BIGSERIAL    PRIMARY KEY,
    name VARCHAR(100) NOT NULL
);

-- A task can belong to a project, or to none (project_id NULL).
CREATE TABLE tasks (
    id         BIGSERIAL    PRIMARY KEY,
    title      VARCHAR(200) NOT NULL,
    completed  BOOLEAN      NOT NULL DEFAULT FALSE,
    project_id BIGINT       REFERENCES projects (id)
);

-- GET /api/projects/{id}/tasks searches tasks by project_id: the index makes it fast.
CREATE INDEX idx_tasks_project_id ON tasks (project_id);
