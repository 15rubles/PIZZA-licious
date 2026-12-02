import { ApiError, errorMessage, Icon, LogoMark, PizzaArt, useLogin, useMe, useRegister } from '@pizza/shared'
import { useState, type FormEvent } from 'react'
import { Link, Navigate, useLocation, useNavigate } from 'react-router'

export function LoginPage() {
  const me = useMe()
  const location = useLocation()
  const navigate = useNavigate()
  const from = (location.state as { from?: string } | null)?.from ?? '/'
  const [mode, setMode] = useState<'login' | 'register'>('login')
  const login = useLogin('CUSTOMER')
  const register = useRegister()
  const active = mode === 'login' ? login : register
  const fieldErrors = active.error instanceof ApiError ? active.error.fieldErrors : {}

  if (me.data?.role === 'CUSTOMER') return <Navigate to={from} replace />

  function submit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    const form = new FormData(e.currentTarget)
    const email = String(form.get('email') ?? '')
    const password = String(form.get('password') ?? '')
    const done = { onSuccess: () => navigate(from, { replace: true }) }
    if (mode === 'login') login.mutate({ email, password }, done)
    else register.mutate({ email, password, name: String(form.get('name') ?? '') }, done)
  }

  function switchTo(next: 'login' | 'register') {
    setMode(next)
    login.reset()
    register.reset()
  }

  return (
    <div className="login-page">
      <div className="login-hero">
        <Link to="/" className="brand brand-light">
          <LogoMark light />
          <span className="brand-name">PIZZA-licious</span>
        </Link>
        <PizzaArt size={300} meat veggies />
        <div className="stack-xs">
          <p className="login-headline">Build it your way.<br />Watch it bake live.</p>
          <p className="login-sub">Sign in to order and track your pizza from oven to pickup.</p>
        </div>
      </div>

      <div className="login-form-wrap">
        <form className="login-form" onSubmit={submit} noValidate>
          <div role="tablist" aria-label="Account" className="segmented">
            <button type="button" role="tab" aria-selected={mode === 'login'} onClick={() => switchTo('login')}>Sign in</button>
            <button type="button" role="tab" aria-selected={mode === 'register'} onClick={() => switchTo('register')}>Create account</button>
          </div>
          <h1 className="page-title">{mode === 'login' ? 'Welcome back' : 'Create your account'}</h1>

          {active.isError && Object.keys(fieldErrors).length === 0 && (
            <div className="alert alert-error" role="alert"><Icon name="alert" size={22} />{errorMessage(active.error)}</div>
          )}

          {mode === 'register' && (
            <Field id="name" label="Name" autoComplete="name" placeholder="Your name" error={fieldErrors.name} />
          )}
          <Field id="email" label="Email" type="email" autoComplete="email" placeholder="you@example.com" error={fieldErrors.email} />
          <Field
            id="password"
            label="Password"
            type="password"
            autoComplete={mode === 'login' ? 'current-password' : 'new-password'}
            placeholder={mode === 'register' ? 'At least 8 characters' : ''}
            error={fieldErrors.password}
          />

          <button type="submit" className="btn btn-primary btn-xl btn-block" disabled={active.isPending}>
            {active.isPending ? 'One moment…' : mode === 'login' ? 'Sign in' : 'Create account'}
          </button>
          <p className="fine-print center">Kitchen staff sign in on the kitchen app.</p>
        </form>
      </div>
    </div>
  )
}

function Field({ id, label, error, ...input }: {
  id: string
  label: string
  error?: string
  type?: string
  autoComplete?: string
  placeholder?: string
}) {
  return (
    <div className="field">
      <label htmlFor={id}>{label}</label>
      <input
        id={id}
        name={id}
        className="input"
        required
        aria-invalid={error ? true : undefined}
        aria-describedby={error ? `${id}-error` : undefined}
        {...input}
      />
      {error && <span id={`${id}-error`} className="field-error">{label} {error}</span>}
    </div>
  )
}
