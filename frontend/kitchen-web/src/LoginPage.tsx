import { errorMessage, Icon, LogoMark, useLogin, useMe } from '@pizza/shared'
import type { FormEvent } from 'react'
import { Navigate, useNavigate } from 'react-router'

export function LoginPage() {
  const me = useMe()
  const login = useLogin('EMPLOYEE')
  const navigate = useNavigate()

  if (me.data?.role === 'EMPLOYEE') return <Navigate to="/" replace />

  function submit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    const form = new FormData(e.currentTarget)
    login.mutate(
      { email: String(form.get('email') ?? ''), password: String(form.get('password') ?? '') },
      { onSuccess: () => navigate('/', { replace: true }) },
    )
  }

  return (
    <main className="kitchen-login">
      <form className="kitchen-login-card" onSubmit={submit}>
        <div className="kitchen-brand">
          <LogoMark size={48} />
          <span>PIZZA-licious <span className="dim">Kitchen</span></span>
        </div>
        <h1>Staff sign in</h1>
        {login.isError && (
          <div className="alert alert-error" role="alert"><Icon name="alert" size={22} />{errorMessage(login.error)}</div>
        )}
        <div className="field">
          <label htmlFor="email">Email</label>
          <input id="email" name="email" type="email" className="input" autoComplete="username" required />
        </div>
        <div className="field">
          <label htmlFor="password">Password</label>
          <input id="password" name="password" type="password" className="input" autoComplete="current-password" required />
        </div>
        <button type="submit" className="btn btn-primary btn-xl btn-block" disabled={login.isPending}>
          {login.isPending ? 'Signing in…' : 'Sign in'}
        </button>
      </form>
    </main>
  )
}
