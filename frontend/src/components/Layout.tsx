import { Button } from 'react-bootstrap'
import { Outlet } from 'react-router'
import { useAuth } from '../auth/AuthContext'
import { Brand } from './Brand'

export function Layout() {
  const { state, logout } = useAuth()

  return (
    <>
      <header className="topbar">
        <Brand />
        {state.status === 'authenticated' && (
          <div className="user">
            <span className="user-name">
              <span className="visually-hidden">Signed in as </span>
              {state.user.username}
            </span>
            <Button variant="quiet" className="align-end" onClick={() => void logout()}>
              Log out
            </Button>
          </div>
        )}
      </header>
      <main className="page">
        <Outlet />
      </main>
    </>
  )
}
