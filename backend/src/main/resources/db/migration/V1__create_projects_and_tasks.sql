CREATE TABLE projects (
    id   BIGSERIAL    PRIMARY KEY,
    name VARCHAR(100) NOT NULL
);

CREATE TABLE tasks (
    id         BIGSERIAL    PRIMARY KEY,
    title      VARCHAR(200) NOT NULL,
    completed  BOOLEAN      NOT NULL DEFAULT FALSE,
    project_id BIGINT       REFERENCES projects (id)
);

-- For GET /api/projects/{id}/tasks.
CREATE INDEX idx_tasks_project_id ON tasks (project_id);
