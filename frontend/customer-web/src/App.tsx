import { RequireRole } from '@pizza/shared'
import { Link, Route, Routes } from 'react-router'
import { Layout } from './components/Layout.tsx'
import { CartPage } from './pages/CartPage.tsx'
import { LoginPage } from './pages/LoginPage.tsx'
import { MenuPage } from './pages/MenuPage.tsx'
import { OrdersPage } from './pages/OrdersPage.tsx'
import { OrderStatusPage } from './pages/OrderStatusPage.tsx'
import { PizzaBuilder } from './pages/PizzaBuilder.tsx'

export function App() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />
      <Route element={<Layout />}>
        <Route path="/" element={<MenuPage />}>
          <Route path="build" element={<RequireRole role="CUSTOMER"><PizzaBuilder /></RequireRole>} />
        </Route>
        <Route path="/order" element={<RequireRole role="CUSTOMER"><CartPage /></RequireRole>} />
        <Route path="/orders" element={<RequireRole role="CUSTOMER"><OrdersPage /></RequireRole>} />
        <Route path="/orders/:id" element={<RequireRole role="CUSTOMER"><OrderStatusPage /></RequireRole>} />
        <Route path="*" element={<NotFound />} />
      </Route>
    </Routes>
  )
}

function NotFound() {
  return (
    <main className="container narrow-page">
      <h1>Page not found</h1>
      <p className="muted">That page doesn't exist.</p>
      <Link className="btn btn-primary" to="/">Back to the menu</Link>
    </main>
  )
}
