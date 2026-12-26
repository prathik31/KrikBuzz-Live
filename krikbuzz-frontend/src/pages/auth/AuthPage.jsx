import { useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { Eye, EyeOff, Radio, ShieldCheck } from 'lucide-react'
import { getApiErrorMessage } from '../../api/client.js'
import { useAuth } from '../../auth/AuthContext.jsx'
import { Button, Loader } from '../../components/ui/index.jsx'
import './AuthPage.css'

function dashboardPath(role) {
  return role === 'ADMIN' ? '/admin' : '/fan'
}

export function AuthPage({ mode = 'login' }) {
  const isRegister = mode === 'register'
  const navigate = useNavigate()
  const { login, register, error: sessionError } = useAuth()
  const [name, setName] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [showPassword, setShowPassword] = useState(false)
  const [isSubmitting, setIsSubmitting] = useState(false)
  const [formError, setFormError] = useState('')

  async function submit(event) {
    event.preventDefault()
    setFormError('')
    setIsSubmitting(true)
    try {
      const session = isRegister
        ? await register({ name: name.trim(), email: email.trim(), password })
        : await login({ email: email.trim(), password })
      navigate(dashboardPath(session.user.role), { replace: true })
    } catch (error) {
      setFormError(error.response?.status === 401 && !isRegister
        ? 'Email or password is incorrect.'
        : getApiErrorMessage(error, isRegister ? 'Unable to create your account.' : 'Unable to sign in.'))
    } finally {
      setIsSubmitting(false)
    }
  }

  return (
    <main className="auth-page">
      <div className="auth-glow auth-glow-one" />
      <div className="auth-glow auth-glow-two" />
      <div className="auth-layout">
        <section className="auth-brand-panel">
          <Link className="auth-brand" to="/login">
            <span className="auth-brand-mark">K</span>
            <span>KRIKBUZZ <strong>LIVE</strong></span>
          </Link>
          <div className="auth-brand-copy">
            <span className="auth-overline"><Radio size={14} /> THE GAME, IN REAL TIME</span>
            <h1>Every delivery.<br /><span>Every detail.</span></h1>
            <p>Your home for live cricket, detailed scorecards and match insight.</p>
          </div>
          <div className="auth-trust-note">
            <ShieldCheck size={17} />
            <span>Secure sign-in powered by Krikbuzz accounts</span>
          </div>
        </section>

        <section className="auth-form-panel">
          <div className="auth-form-heading">
            <p className="eyebrow">{isRegister ? 'JOIN KRIKBUZZ LIVE' : 'WELCOME BACK'}</p>
            <h2>{isRegister ? 'Create your account' : 'Sign in to your account'}</h2>
            <p>{isRegister ? 'Create a fan account to follow the action.' : 'Enter your credentials to continue.'}</p>
          </div>

          {(formError || sessionError) && (
            <div className="auth-error" role="alert">{formError || sessionError}</div>
          )}

          <form className="auth-form" onSubmit={submit}>
            {isRegister && (
              <label className="auth-field">
                <span>Full name</span>
                <input
                  autoComplete="name"
                  maxLength={100}
                  minLength={1}
                  required
                  value={name}
                  onChange={(event) => setName(event.target.value)}
                />
              </label>
            )}
            <label className="auth-field">
              <span>Email address</span>
              <input
                autoComplete="email"
                maxLength={254}
                required
                type="email"
                value={email}
                onChange={(event) => setEmail(event.target.value)}
              />
            </label>
            <label className="auth-field">
              <span>Password</span>
              <span className="password-input">
                <input
                  autoComplete={isRegister ? 'new-password' : 'current-password'}
                  maxLength={72}
                  minLength={6}
                  required
                  type={showPassword ? 'text' : 'password'}
                  value={password}
                  onChange={(event) => setPassword(event.target.value)}
                />
                <button
                  className="password-toggle"
                  type="button"
                  aria-label={showPassword ? 'Hide password' : 'Show password'}
                  onClick={() => setShowPassword((value) => !value)}
                >
                  {showPassword ? <EyeOff size={17} /> : <Eye size={17} />}
                </button>
              </span>
              {isRegister && <small>Use 6–72 characters.</small>}
            </label>
            <Button className="auth-submit" size="large" type="submit" disabled={isSubmitting}>
              {isSubmitting ? <Loader label={isRegister ? 'Creating account' : 'Signing in'} /> : isRegister ? 'Create account' : 'Sign in'}
            </Button>
          </form>

          <p className="auth-switch">
            {isRegister ? 'Already have an account?' : 'New to Krikbuzz Live?'}
            {' '}
            <Link to={isRegister ? '/login' : '/register'}>
              {isRegister ? 'Sign in' : 'Create an account'}
            </Link>
          </p>
          <p className="auth-legal">By continuing, you agree to use your Krikbuzz account responsibly.</p>
        </section>
      </div>
    </main>
  )
}
