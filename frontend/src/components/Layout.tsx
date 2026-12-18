import { Button, Container, Navbar } from 'react-bootstrap'
import { Link, Outlet } from 'react-router'
import { useAuth } from '../auth/AuthContext'

/** The bar at the top, and the current page under it. */
export function Layout() {
  const { state, logout } = useAuth()

  return (
    <>
      <Navbar bg="dark" data-bs-theme="dark" className="mb-4">
        <Container>
          <Navbar.Brand as={Link} to="/">
            TaskBoard
          </Navbar.Brand>
          {state.status === 'authenticated' && (
            <div className="d-flex align-items-center gap-3">
              <Navbar.Text>
                Signed in as <strong>{state.user.username}</strong>
              </Navbar.Text>
              <Button variant="outline-light" size="sm" onClick={() => void logout()}>
                Log out
              </Button>
            </div>
          )}
        </Container>
      </Navbar>
      <Container>
        <Outlet />
      </Container>
    </>
  )
}
