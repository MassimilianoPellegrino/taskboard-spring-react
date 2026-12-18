import { useEffect, useState, type FormEvent } from 'react'
import { Alert, Button, Card, Form, InputGroup, ListGroup, Spinner } from 'react-bootstrap'
import { Link } from 'react-router'
import { createProject, getProjects } from '../api/taskboard'
import type { Project } from '../api/types'
import { errorMessage, fieldErrors } from '../components/errors'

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
      <h1 className="h3 mb-4">Your projects</h1>

      <Card className="mb-4">
        <Card.Body>
          <Form onSubmit={handleCreate} noValidate>
            <InputGroup hasValidation>
              <Form.Control
                placeholder="New project name"
                aria-label="New project name"
                value={name}
                onChange={(e) => setName(e.target.value)}
                isInvalid={nameError !== null}
              />
              <Button type="submit" disabled={submitting}>
                Add project
              </Button>
              <Form.Control.Feedback type="invalid">{nameError}</Form.Control.Feedback>
            </InputGroup>
          </Form>
        </Card.Body>
      </Card>

      {loadError !== null && <Alert variant="danger">{loadError}</Alert>}
      {projects === null && loadError === null && <Spinner animation="border" />}
      {projects !== null && projects.length === 0 && (
        <p className="text-body-secondary">No projects yet: create the first one above.</p>
      )}
      {projects !== null && projects.length > 0 && (
        <ListGroup>
          {projects.map((project) => (
            <ListGroup.Item key={project.id} action as={Link} to={`/projects/${project.id}`}>
              {project.name}
            </ListGroup.Item>
          ))}
        </ListGroup>
      )}
    </>
  )
}
