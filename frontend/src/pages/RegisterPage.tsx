import { useState, type FormEvent } from 'react'
import { Alert, Button, Card, Form } from 'react-bootstrap'
import { Link, Navigate, useNavigate } from 'react-router'
import { register } from '../api/taskboard'
import { useAuth } from '../auth/AuthContext'
import { errorMessage, fieldErrors } from '../components/errors'

export function RegisterPage() {
  const { state, login } = useAuth()
  const navigate = useNavigate()
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState<string | null>(null)
  // The messages of the backend's validation (400), next to their field.
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [submitting, setSubmitting] = useState(false)

  if (state.status === 'authenticated') {
    return <Navigate to="/" replace />
  }

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    setSubmitting(true)
    setError(null)
    setErrors({})
    try {
      await register(username, password)
      await login(username, password)
      navigate('/', { replace: true })
    } catch (e) {
      const byField = fieldErrors(e)
      setErrors(byField)
      if (Object.keys(byField).length === 0) {
        setError(errorMessage(e))
      }
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <Card className="mx-auto" style={{ maxWidth: 420 }}>
      <Card.Body>
        <Card.Title as="h1" className="h4 mb-3">
          Create an account
        </Card.Title>
        {error !== null && <Alert variant="danger">{error}</Alert>}
        {/* noValidate: the rules are checked by the backend, and its messages are shown here */}
        <Form onSubmit={handleSubmit} noValidate>
          <Form.Group className="mb-3" controlId="username">
            <Form.Label>Username</Form.Label>
            <Form.Control
              value={username}
              onChange={(e) => setUsername(e.target.value)}
              isInvalid={errors.username !== undefined}
              autoComplete="username"
              autoFocus
            />
            <Form.Control.Feedback type="invalid">{errors.username}</Form.Control.Feedback>
            {errors.username === undefined && <Form.Text>3 to 50 letters, digits, dots, underscores or hyphens.</Form.Text>}
          </Form.Group>
          <Form.Group className="mb-3" controlId="password">
            <Form.Label>Password</Form.Label>
            <Form.Control
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              isInvalid={errors.password !== undefined}
              autoComplete="new-password"
            />
            <Form.Control.Feedback type="invalid">{errors.password}</Form.Control.Feedback>
            {errors.password === undefined && <Form.Text>At least 8 characters.</Form.Text>}
          </Form.Group>
          <Button type="submit" disabled={submitting} className="w-100">
            {submitting ? 'Creating...' : 'Create account'}
          </Button>
        </Form>
        <p className="mt-3 mb-0 text-center">
          Already registered? <Link to="/login">Log in</Link>
        </p>
      </Card.Body>
    </Card>
  )
}
