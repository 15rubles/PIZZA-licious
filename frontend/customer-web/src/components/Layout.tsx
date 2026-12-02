import { Icon, LogoMark, money, useLogout, useMe } from '@pizza/shared'
import { useEffect } from 'react'
import { Link, NavLink, Outlet, useLocation, useNavigate } from 'react-router'
import { useCart } from '../data.ts'

export function Layout() {
  useScrollToHash()
  return (
    <div className="app">
      <Header />
      <Outlet />
      <footer className="site-footer">
        <div className="container footer-row">
          <span className="footer-brand">PIZZA-licious</span>
          <span>Capstone 2 · Spring Boot + PostgreSQL + React</span>
        </div>
      </footer>
    </div>
  )
}

function useScrollToHash() {
  const { hash, pathname } = useLocation()
  useEffect(() => {
    if (hash) {
      document.getElementById(hash.slice(1))?.scrollIntoView({ behavior: 'smooth', block: 'start' })
    } else if (pathname !== '/build') {
      window.scrollTo({ top: 0 })
    }
  }, [hash, pathname])
}

function Header() {
  const me = useMe()
  const { cart } = useCart()
  const logout = useLogout()
  const navigate = useNavigate()
  const user = me.data?.role === 'CUSTOMER' ? me.data : null
  const count = cart?.items.length ?? 0

  return (
    <header className="site-header">
      <div className="container header-row">
        <Link to="/" className="brand">
          <LogoMark />
          <span className="brand-text">
            <span className="brand-name">PIZZA-licious</span>
            <span className="brand-tagline">Fresh from the oven</span>
          </span>
        </Link>

        <nav aria-label="Menu sections" className="header-nav">
          <Link to="/#pizza">Pizza</Link>
          <Link to="/#drinks">Drinks</Link>
          <Link to="/#sides">Garlic knots</Link>
        </nav>

        <div className="header-actions">
          {user ? (
            <>
              <NavLink to="/orders" className="btn header-link">
                <Icon name="receipt" /> My orders
              </NavLink>
              <span className="header-hello">Hi, {user.name}</span>
              <button
                type="button"
                className="btn btn-soft"
                disabled={logout.isPending}
                onClick={() => logout.mutate(undefined, { onSettled: () => navigate('/') })}
              >
                Sign out
              </button>
            </>
          ) : (
            <Link to="/login" className="btn btn-soft">Sign in</Link>
          )}
          <Link to="/order" className="btn btn-primary cart-button" aria-label={`Cart, ${count} items, ${money(cart?.total)}`}>
            Cart
            <span className="cart-divider" aria-hidden="true" />
            <span aria-hidden="true">{count > 0 ? `${count} · ${money(cart?.total)}` : '0'}</span>
          </Link>
        </div>
      </div>
    </header>
  )
}
