import { Spinner } from 'react-bootstrap'
import { Navigate, Outlet, useLocation } from 'react-router'
import { useAuth } from './AuthContext'

/**
 * The pages inside it are only for logged-in users. The others go to /login,
 * which brings them back here after the login (the "from" in the state).
 */
export function RequireAuth() {
  const { state } = useAuth()
  const location = useLocation()

  if (state.status === 'loading') {
    return (
      <div className="d-flex justify-content-center mt-5">
        <Spinner animation="border" role="status">
          <span className="visually-hidden">Loading...</span>
        </Spinner>
      </div>
    )
  }
  if (state.status === 'anonymous') {
    return <Navigate to="/login" replace state={{ from: location.pathname }} />
  }
  return <Outlet />
}
