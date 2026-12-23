import { Navigate, Outlet, useLocation } from 'react-router'
import { Loading } from '../components/Loading'
import { useAuth } from './AuthContext'

/**
 * The pages inside it are only for logged-in users. The others go to /login,
 * which brings them back here after the login (the "from" in the state).
 */
export function RequireAuth() {
  const { state } = useAuth()
  const location = useLocation()

  if (state.status === 'loading') {
    return <Loading />
  }
  if (state.status === 'anonymous') {
    return <Navigate to="/login" replace state={{ from: location.pathname }} />
  }
  return <Outlet />
}
