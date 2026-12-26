import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react'
import { api } from '../api/client.js'

const TOKEN_KEY = 'krikbuzzToken'
const ROLE_KEY = 'krikbuzzRole'
const NAME_KEY = 'krikbuzzName'
const EMAIL_KEY = 'krikbuzzEmail'

const AuthContext = createContext(null)

function clearStoredSession() {
  sessionStorage.removeItem(TOKEN_KEY)
  sessionStorage.removeItem(ROLE_KEY)
  sessionStorage.removeItem(NAME_KEY)
  sessionStorage.removeItem(EMAIL_KEY)
}

function readStoredSession() {
  const token = sessionStorage.getItem(TOKEN_KEY)
  const role = sessionStorage.getItem(ROLE_KEY)
  if (!token || (role !== 'FAN' && role !== 'ADMIN')) return null
  return {
    token,
    user: {
      role,
      name: sessionStorage.getItem(NAME_KEY) || '',
      email: sessionStorage.getItem(EMAIL_KEY) || '',
    },
  }
}

export function AuthProvider({ children }) {
  const [auth, setAuth] = useState(() => {
    const stored = readStoredSession()
    return {
      status: sessionStorage.getItem(TOKEN_KEY) ? 'checking' : 'unauthenticated',
      session: stored,
      error: null,
    }
  })

  useEffect(() => {
    const token = sessionStorage.getItem(TOKEN_KEY)
    if (!token) return undefined

    const stored = readStoredSession()
    if (!stored) {
      clearStoredSession()
      setAuth({
        status: 'unauthenticated',
        session: null,
        error: 'Please sign in again to restore your account profile.',
      })
      return undefined
    }

    const controller = new AbortController()
    let active = true
    api.get('/api/matches', { signal: controller.signal })
      .then(() => {
        if (active) setAuth({ status: 'authenticated', session: stored, error: null })
      })
      .catch((error) => {
        if (!active) return
        if (error.response?.status === 401 || error.response?.status === 403) {
          clearStoredSession()
          setAuth({
            status: 'unauthenticated',
            session: null,
            error: 'Your saved session is no longer valid. Please sign in again.',
          })
          return
        }
        setAuth({
          status: 'error',
          session: null,
          error: 'We could not verify your saved session. Please try signing in again.',
        })
      })

    return () => {
      active = false
      controller.abort()
    }
  }, [])

  useEffect(() => {
    function handleUnauthorized() {
      clearStoredSession()
      setAuth({
        status: 'unauthenticated',
        session: null,
        error: 'Your session has expired. Please sign in again.',
      })
    }
    window.addEventListener('krikbuzz:unauthorized', handleUnauthorized)
    return () => window.removeEventListener('krikbuzz:unauthorized', handleUnauthorized)
  }, [])

  const saveAuthResponse = useCallback((result) => {
    if (!result.token || (result.role !== 'FAN' && result.role !== 'ADMIN')) {
      throw new Error('The server returned an incomplete account profile.')
    }
    const session = {
      token: result.token,
      user: {
        role: result.role,
        name: result.name || '',
        email: result.email || '',
      },
    }
    sessionStorage.setItem(TOKEN_KEY, session.token)
    sessionStorage.setItem(ROLE_KEY, session.user.role)
    sessionStorage.setItem(NAME_KEY, session.user.name)
    sessionStorage.setItem(EMAIL_KEY, session.user.email)
    setAuth({ status: 'authenticated', session, error: null })
    return session
  }, [])

  const login = useCallback(async (credentials) => {
    const { data } = await api.post('/api/auth/login', credentials)
    return saveAuthResponse(data)
  }, [saveAuthResponse])

  const register = useCallback(async (details) => {
    const { data } = await api.post('/api/auth/signup', details)
    return saveAuthResponse(data)
  }, [saveAuthResponse])

  const logout = useCallback(() => {
    clearStoredSession()
    setAuth({ status: 'unauthenticated', session: null, error: null })
  }, [])

  const value = useMemo(() => ({
    ...auth,
    user: auth.session?.user || null,
    token: auth.session?.token || '',
    login,
    register,
    logout,
  }), [auth, login, logout, register])

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function useAuth() {
  const context = useContext(AuthContext)
  if (!context) throw new Error('useAuth must be used inside AuthProvider')
  return context
}
