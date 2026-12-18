// Who is logged in, available to every component with useAuth().
// The state lives in AuthProvider; here only its type, the context and the hook.

import { createContext, useContext } from 'react'
import type { User } from '../api/types'

export type AuthState =
  /** At startup, while we try to restore the session with the refresh cookie. */
  | { status: 'loading' }
  | { status: 'anonymous' }
  | { status: 'authenticated'; user: User }

export interface AuthContextValue {
  state: AuthState
  login: (username: string, password: string) => Promise<void>
  logout: () => Promise<void>
}

export const AuthContext = createContext<AuthContextValue | null>(null)

export function useAuth(): AuthContextValue {
  const value = useContext(AuthContext)
  if (value === null) {
    throw new Error('useAuth must be used inside <AuthProvider>')
  }
  return value
}
