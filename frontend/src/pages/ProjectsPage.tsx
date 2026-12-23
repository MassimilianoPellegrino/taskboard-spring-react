import { useEffect, useState, type FormEvent } from 'react'
import { Alert, Button, Form } from 'react-bootstrap'
import { Link } from 'react-router'
import { createProject, getProjects } from '../api/taskboard'
import type { Project } from '../api/types'
import { errorMessage, fieldErrors } from '../components/errors'
import { ChevronRightIcon } from '../components/icons'
import { Loading } from '../components/Loading'

export function ProjectsPage() {
  const [projects, setProjects] = useState<Project[] | null>(null)
  const [loadError, setLoadError] = useState<string | null>(null)
  const [name, setName] = useState('')
  const [nameError, setNameError] = useState<string | null>(null)
  const [submitting, setSubmitting] = useState(false)

  useEffect(() => {
    // If the user leaves the page before the answer arrives, the answer is ignored.
    let cancelled = false
    getProjects()
      .then((loaded) => {
        if (!cancelled) setProjects(loaded)
      })
      .catch((e: unknown) => {
        if (!cancelled) setLoadError(errorMessage(e))
      })
    return () => {
      cancelled = true
    }
  }, [])

  async function handleCreate(event: FormEvent) {
    event.preventDefault()
    setSubmitting(true)
    setNameError(null)
    try {
      const created = await createProject(name)
      setProjects((current) => [...(current ?? []), created])
      setName('')
    } catch (e) {
      setNameError(fieldErrors(e).name ?? errorMessage(e))
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <>
      <title>Your projects · TaskBoard</title>
      <h1>Your projects</h1>

      <Form onSubmit={handleCreate} noValidate className="add-form">
        <Form.Control
          placeholder="New project"
          aria-label="New project name"
          aria-describedby="project-name-error"
          value={name}
          onChange={(e) => setName(e.target.value)}
          isInvalid={nameError !== null}
        />
        <Button type="submit" disabled={submitting}>
          Add project
        </Button>
        <Form.Control.Feedback type="invalid" id="project-name-error" className={nameError !== null ? 'd-block' : ''}>
          {nameError}
        </Form.Control.Feedback>
      </Form>

      {loadError !== null && <Alert variant="danger">{loadError}</Alert>}
      {projects === null && loadError === null && <Loading />}
      {projects !== null && projects.length === 0 && (
        <div className="empty">
          <strong>No projects yet</strong>
          Give the first one a name, then add its tasks.
        </div>
      )}
      {projects !== null && projects.length > 0 && (
        <ul className="rows">
          {projects.map((project) => (
            <li key={project.id}>
              <Link to={`/projects/${project.id}`} className="project-link">
                <span className="monogram" aria-hidden="true">
                  {[...project.name.trim()][0]?.toUpperCase()}
                </span>
                <span className="text-break">{project.name}</span>
                <ChevronRightIcon />
              </Link>
            </li>
          ))}
        </ul>
      )}
    </>
  )
}
