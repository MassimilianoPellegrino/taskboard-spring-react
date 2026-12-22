import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { Alert, Badge, Button, Card, Form, InputGroup, ListGroup, Modal, Pagination, Spinner } from 'react-bootstrap'
import { Link, useNavigate, useParams, useSearchParams } from 'react-router'
import { ApiError } from '../api/client'
import { completeTask, createTask, deleteProject, deleteTask, getProject, getProjectTasks } from '../api/taskboard'
import type { Page, Project, Task } from '../api/types'
import { errorMessage, fieldErrors } from '../components/errors'

export function ProjectTasksPage() {
  const projectId = Number(useParams().id)
  const navigate = useNavigate()
  // The page number is in the address (?page=2, counted from 1 for people): reload and back keep it.
  const [searchParams, setSearchParams] = useSearchParams()
  const pageNumber = Math.max(Number(searchParams.get('page') ?? '1') || 1, 1) - 1

  const [project, setProject] = useState<Project | null>(null)
  const [tasks, setTasks] = useState<Page<Task> | null>(null)
  const [notFound, setNotFound] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [title, setTitle] = useState('')
  const [titleError, setTitleError] = useState<string | null>(null)
  const [submitting, setSubmitting] = useState(false)
  const [confirmingDelete, setConfirmingDelete] = useState(false)
  const [deleting, setDeleting] = useState(false)

  const loadTasks = useCallback(() => getProjectTasks(projectId, pageNumber).then(setTasks), [projectId, pageNumber])

  useEffect(() => {
    let cancelled = false
    Promise.all([getProject(projectId), getProjectTasks(projectId, pageNumber)])
      .then(([loadedProject, loadedTasks]) => {
        if (!cancelled) {
          setProject(loadedProject)
          setTasks(loadedTasks)
        }
      })
      .catch((e: unknown) => {
        if (cancelled) return
        // 404 also for the projects of other users: the backend does not tell them apart.
        if (e instanceof ApiError && e.status === 404) {
          setNotFound(true)
        } else {
          setError(errorMessage(e))
        }
      })
    return () => {
      cancelled = true
    }
  }, [projectId, pageNumber])

  /** Runs a change, then reloads the current page: counts and pages stay right. */
  async function change(action: () => Promise<unknown>) {
    setError(null)
    try {
      await action()
      await loadTasks()
    } catch (e) {
      setError(errorMessage(e))
    }
  }

  async function handleCreate(event: FormEvent) {
    event.preventDefault()
    setSubmitting(true)
    setTitleError(null)
    try {
      await createTask(title, projectId)
      setTitle('')
      await loadTasks()
    } catch (e) {
      setTitleError(fieldErrors(e).title ?? errorMessage(e))
    } finally {
      setSubmitting(false)
    }
  }

  async function handleDeleteProject() {
    setError(null)
    setDeleting(true)
    try {
      await deleteProject(projectId)
      // replace: the "back" button must not return to a project that no longer exists.
      await navigate('/', { replace: true })
    } catch (e) {
      setError(errorMessage(e))
      setConfirmingDelete(false)
      setDeleting(false)
    }
  }

  function goToPage(number: number) {
    setSearchParams({ page: String(number + 1) })
  }

  if (notFound) {
    return (
      <Alert variant="warning">
        Project not found. <Link to="/">Back to your projects</Link>
      </Alert>
    )
  }

  return (
    <>
      <p className="mb-2">
        <Link to="/">&larr; All projects</Link>
      </p>
      <div className="d-flex align-items-start gap-3 mb-4">
        <h1 className="h3 mb-0 text-break">{project?.name ?? 'Loading...'}</h1>
        {project !== null && (
          <Button
            size="sm"
            variant="outline-danger"
            className="ms-auto flex-shrink-0"
            onClick={() => setConfirmingDelete(true)}
          >
            Delete project
          </Button>
        )}
      </div>

      <Modal show={confirmingDelete} onHide={() => setConfirmingDelete(false)} aria-labelledby="delete-project-title">
        <Modal.Header closeButton>
          <Modal.Title id="delete-project-title" className="h5">
            Delete this project?
          </Modal.Title>
        </Modal.Header>
        <Modal.Body className="text-break">
          <strong>{project?.name}</strong> and all its tasks will be deleted. This cannot be undone.
        </Modal.Body>
        <Modal.Footer>
          <Button variant="secondary" onClick={() => setConfirmingDelete(false)}>
            Cancel
          </Button>
          <Button variant="danger" disabled={deleting} onClick={() => void handleDeleteProject()}>
            Delete project
          </Button>
        </Modal.Footer>
      </Modal>

      <Card className="mb-4">
        <Card.Body>
          <Form onSubmit={handleCreate} noValidate>
            <InputGroup hasValidation>
              <Form.Control
                placeholder="New task"
                aria-label="New task title"
                value={title}
                onChange={(e) => setTitle(e.target.value)}
                isInvalid={titleError !== null}
              />
              <Button type="submit" disabled={submitting || project === null}>
                Add task
              </Button>
              <Form.Control.Feedback type="invalid">{titleError}</Form.Control.Feedback>
            </InputGroup>
          </Form>
        </Card.Body>
      </Card>

      {error !== null && <Alert variant="danger">{error}</Alert>}
      {tasks === null && error === null && <Spinner animation="border" />}
      {tasks !== null && tasks.page.totalElements === 0 && (
        <p className="text-body-secondary">No tasks in this project yet.</p>
      )}
      {tasks !== null && tasks.content.length > 0 && (
        <ListGroup className="mb-3">
          {tasks.content.map((task) => (
            <ListGroup.Item key={task.id} className="d-flex align-items-center gap-2">
              <span className={task.completed ? 'text-decoration-line-through text-body-secondary' : ''}>
                {task.title}
              </span>
              {task.completed && <Badge bg="success">Done</Badge>}
              <div className="ms-auto d-flex gap-2">
                {!task.completed && (
                  <Button size="sm" variant="outline-success" onClick={() => void change(() => completeTask(task.id))}>
                    Complete
                  </Button>
                )}
                <Button size="sm" variant="outline-danger" onClick={() => void change(() => deleteTask(task.id))}>
                  Delete
                </Button>
              </div>
            </ListGroup.Item>
          ))}
        </ListGroup>
      )}
      {tasks !== null && tasks.page.totalPages > 1 && (
        <Pagination>
          <Pagination.Prev disabled={pageNumber === 0} onClick={() => goToPage(pageNumber - 1)} />
          <Pagination.Item active>
            {pageNumber + 1} / {tasks.page.totalPages}
          </Pagination.Item>
          <Pagination.Next
            disabled={pageNumber + 1 >= tasks.page.totalPages}
            onClick={() => goToPage(pageNumber + 1)}
          />
        </Pagination>
      )}
      {tasks !== null && tasks.page.totalElements > 0 && tasks.content.length === 0 && (
        <Alert variant="info">
          This page is empty. <Alert.Link onClick={() => goToPage(0)}>Go to the first page</Alert.Link>
        </Alert>
      )}
    </>
  )
}
