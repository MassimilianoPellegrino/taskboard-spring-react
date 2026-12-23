import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react'
import { Alert, Button, Form, Modal } from 'react-bootstrap'
import { Link, useNavigate, useParams, useSearchParams } from 'react-router'
import { ApiError } from '../api/client'
import {
  completeTask,
  createTask,
  deleteProject,
  deleteTask,
  getProject,
  getProjectTasks,
  PAGE_SIZE,
  reopenTask,
} from '../api/taskboard'
import type { Page, Project, Task } from '../api/types'
import { errorMessage, fieldErrors } from '../components/errors'
import { ArrowLeftIcon, TrashIcon } from '../components/icons'
import { Loading } from '../components/Loading'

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
  const headingRef = useRef<HTMLHeadingElement>(null)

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

  async function handleToggle(task: Task) {
    setError(null)
    try {
      await (task.completed ? reopenTask(task.id) : completeTask(task.id))
      await loadTasks()
    } catch (e) {
      setError(errorMessage(e))
    }
  }

  async function handleDelete(task: Task) {
    setError(null)
    try {
      await deleteTask(task.id)
      // The button that had the focus is gone: without this, keyboard users restart from the top of the page.
      headingRef.current?.focus()
      if (tasks?.content.length === 1 && pageNumber > 0) {
        goToPage(pageNumber - 1)
      } else {
        await loadTasks()
      }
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
      // Tasks are ordered by id, so the new one is on the last page: go there, or it seems that nothing happened.
      const lastPage = Math.floor((tasks?.page.totalElements ?? 0) / PAGE_SIZE)
      if (lastPage !== pageNumber) {
        goToPage(lastPage)
      } else {
        await loadTasks()
      }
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

  const total = tasks?.page.totalElements ?? 0

  return (
    <>
      <title>{`${project?.name ?? 'Project'} · TaskBoard`}</title>
      <Link to="/" className="back-link">
        <ArrowLeftIcon />
        All projects
      </Link>
      <div className="d-flex align-items-start justify-content-between gap-3">
        <h1 ref={headingRef} tabIndex={-1} className="mb-0 text-break">
          {project?.name}
        </h1>
        {project !== null && (
          <Button variant="outline-danger" className="flex-shrink-0" onClick={() => setConfirmingDelete(true)}>
            <TrashIcon />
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
          <Button variant="quiet" onClick={() => setConfirmingDelete(false)}>
            Cancel
          </Button>
          <Button variant="danger" disabled={deleting} onClick={() => void handleDeleteProject()}>
            Delete project
          </Button>
        </Modal.Footer>
      </Modal>

      <Form onSubmit={handleCreate} noValidate className="add-form">
        <Form.Control
          placeholder="New task"
          aria-label="New task title"
          aria-describedby="task-title-error"
          value={title}
          onChange={(e) => setTitle(e.target.value)}
          isInvalid={titleError !== null}
        />
        <Button type="submit" disabled={submitting || project === null}>
          Add task
        </Button>
        <Form.Control.Feedback type="invalid" id="task-title-error" className={titleError !== null ? 'd-block' : ''}>
          {titleError}
        </Form.Control.Feedback>
      </Form>

      {error !== null && <Alert variant="danger">{error}</Alert>}
      {tasks === null && error === null && <Loading />}
      {tasks !== null && total === 0 && (
        <div className="empty">
          <strong>No tasks yet</strong>
          Add the first thing to do.
        </div>
      )}
      {tasks !== null && tasks.content.length > 0 && (
        <ul className="rows">
          {tasks.content.map((task) => (
            <li key={task.id} className={task.completed ? 'task task-done' : 'task'}>
              <label className="task-label">
                <input
                  type="checkbox"
                  className="task-check"
                  checked={task.completed}
                  onChange={() => void handleToggle(task)}
                />
                <span className="task-title">{task.title}</span>
              </label>
              <Button
                variant="quiet-danger"
                className="icon-button"
                aria-label={`Delete: ${task.title}`}
                title="Delete"
                onClick={() => void handleDelete(task)}
              >
                <TrashIcon />
              </Button>
            </li>
          ))}
        </ul>
      )}
      {tasks !== null && tasks.page.totalPages > 1 && (
        <nav className="pager" aria-label="Pages of tasks">
          <Button variant="quiet" disabled={pageNumber === 0} onClick={() => goToPage(pageNumber - 1)}>
            Previous
          </Button>
          <span>
            Page {pageNumber + 1} of {tasks.page.totalPages}, {total} tasks
          </span>
          <Button
            variant="quiet"
            disabled={pageNumber + 1 >= tasks.page.totalPages}
            onClick={() => goToPage(pageNumber + 1)}
          >
            Next
          </Button>
        </nav>
      )}
      {tasks !== null && total > 0 && tasks.content.length === 0 && (
        <Alert variant="info">
          This page is empty. <Alert.Link onClick={() => goToPage(0)}>Go to the first page</Alert.Link>
        </Alert>
      )}
    </>
  )
}
