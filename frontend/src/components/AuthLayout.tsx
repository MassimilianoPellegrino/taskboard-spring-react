import { Outlet } from 'react-router'
import { Brand } from './Brand'

export function AuthLayout() {
  return (
    <main className="auth">
      <Brand />
      <div className="auth-panel">
        <Outlet />
      </div>
    </main>
  )
}
