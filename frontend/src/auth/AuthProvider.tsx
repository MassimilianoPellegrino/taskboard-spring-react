import { useCallback, useEffect, useMemo, useState, type ReactNode } from 'react'
import { onSessionExpired, refreshAccessToken } from '../api/client'
import * as api from '../api/taskboard'
import { AuthContext, type AuthState } from './AuthContext'

export function AuthProvider({ children }: { children: ReactNode }) {
  const [state, setState] = useState<AuthState>({ status: 'loading' })

  useEffect(() => {
    let cancelled = false

    // At startup the access token is not there (it is only in memory, and the page has just loaded).
    // If the browser still has the refresh cookie, the session continues: we get a new access token.
    // In development StrictMode runs this effect twice: the single-flight refresh makes it one request.
    async function restoreSession() {
      const token = await refreshAccessToken()
      const user = token === null ? null : await api.getMe()
      if (!cancelled) {
        setState(user === null ? { status: 'anonymous' } : { status: 'authenticated', user })
      }
    }
    restoreSession().catch(() => {
      if (!cancelled) {
        setState({ status: 'anonymous' })
      }
    })

    // When a refresh fails in the middle of the work (session revoked or expired), back to the login.
    const stopListening = onSessionExpired(() => setState({ status: 'anonymous' }))

    return () => {
      cancelled = true
      stopListening()
    }
  }, [])

  const login = useCallback(async (username: string, password: string) => {
    await api.login(username, password)
    const user = await api.getMe()
    setState({ status: 'authenticated', user })
  }, [])

  const logout = useCallback(async () => {
    try {
      await api.logout()
    } finally {
      setState({ status: 'anonymous' })
    }
  }, [])

  const value = useMemo(() => ({ state, login, logout }), [state, login, logout])

  return <AuthContext value={value}>{children}</AuthContext>
}
