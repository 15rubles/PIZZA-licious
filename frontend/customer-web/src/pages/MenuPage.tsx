import {
  errorMessage,
  Icon,
  money,
  PizzaArt,
  useMe,
  useToast,
  type DrinkFlavor,
  type Menu,
  type SignatureOption,
} from '@pizza/shared'
import { useState } from 'react'
import { Link, Outlet, useLocation, useNavigate } from 'react-router'
import { DrinkDialog } from '../components/DrinkDialog.tsx'
import { useAddItem, useMenu, type AddItem } from '../data.ts'

const DRINK_COLORS: Record<DrinkFlavor, string> = {
  COLA: '#5A2E1E',
  DIET_COLA: '#7A4A35',
  LEMONADE: '#F2D35B',
  ICED_TEA: '#B9702A',
  ROOT_BEER: '#4A2618',
}

export function MenuPage() {
  const menu = useMenu()

  return (
    <>
      <main className="container menu-page">
        <Offers />
        {menu.isPending && <p className="page-loading">Loading the menu…</p>}
        {menu.isError && (
          <div className="alert alert-error" role="alert">
            <Icon name="alert" size={22} /> Couldn't load the menu. {errorMessage(menu.error)}
          </div>
        )}
        {menu.data && <MenuSections menu={menu.data} />}
      </main>
      <Outlet />
    </>
  )
}

function Offers() {
  return (
    <section aria-label="Offers" className="offers">
      <div className="offer offer-accent">
        <span className="eyebrow">Promo code</span>
        <span className="offer-title">PIZZA10 · 10% off</span>
        <span className="muted">Enter it at checkout. Works on any order.</span>
      </div>
      <div className="offer offer-yellow">
        <span className="eyebrow">Build your own</span>
        <span className="offer-title">From $8.50</span>
        <span className="muted">Pick crust, size and up to 28 toppings.</span>
      </div>
      <div className="offer offer-green">
        <span className="eyebrow">Live tracking</span>
        <span className="offer-title">Watch it bake</span>
        <span className="muted">Status updates the moment the kitchen moves your order.</span>
      </div>
    </section>
  )
}

function useAddFromMenu() {
  const me = useMe()
  const add = useAddItem()
  const toast = useToast()
  const navigate = useNavigate()
  const location = useLocation()
  return {
    pending: add.isPending,
    add(item: AddItem, label: string, onDone?: () => void) {
      if (me.data?.role !== 'CUSTOMER') {
        navigate('/login', { state: { from: location.pathname } })
        return
      }
      add.mutate(item, {
        onSuccess: () => {
          toast(<><strong>{label}</strong> added to your order.</>)
          onDone?.()
        },
        onError: (e) => toast(errorMessage(e)),
      })
    },
  }
}

function MenuSections({ menu }: { menu: Menu }) {
  const { add, pending } = useAddFromMenu()
  const [drink, setDrink] = useState<DrinkFlavor | null>(null)
  const [knots, setKnots] = useState(2)
  const minDrink = Math.min(...menu.drinkSizes.map((d) => d.price))
  const minPizza = Math.min(...menu.sizes.map((s) => s.crustPrice))

  return (
    <>
      <nav aria-label="Categories" className="category-tabs">
        <a href="#pizza" className="category-tab active">Pizza</a>
        <a href="#drinks" className="category-tab">Drinks</a>
        <a href="#sides" className="category-tab">Garlic knots</a>
      </nav>

      <section id="pizza" aria-labelledby="pizza-h" className="menu-section">
        <h2 id="pizza-h" className="section-title">Pizza</h2>
        <div className="pizza-grid">
          <article className="build-card">
            <PizzaArt size={230} cheese meat={false} />
            <div className="build-card-body">
              <span className="eyebrow">Your recipe</span>
              <h3>Build your own pizza</h3>
              <p>
                Choose crust, size, meats, cheeses, veggies, sauces and stuffed crust, one step at a time.
                Regular toppings are always free.
              </p>
              <div className="row-wrap">
                <span className="price-lg">from {money(minPizza)}</span>
                <Link to="/build" className="btn btn-primary btn-lg">Start building</Link>
              </div>
            </div>
          </article>

          {menu.signaturePizzas.map((pizza) => (
            <SignatureCard
              key={pizza.key}
              pizza={pizza}
              menu={menu}
              disabled={pending}
              onAdd={() => add({ kind: 'pizza', body: { signature: pizza.key } }, pizza.name)}
            />
          ))}
        </div>
      </section>

      <section id="drinks" aria-labelledby="drinks-h" className="menu-section">
        <div className="section-head">
          <h2 id="drinks-h" className="section-title">Drinks</h2>
          <span className="muted">{menu.drinkSizes.map((d) => `${d.name} ${money(d.price)}`).join(' · ')}</span>
        </div>
        <div className="drink-grid">
          {menu.drinkFlavors.map((flavor) => (
            <article key={flavor.code} className="drink-card">
              <svg width="72" height="96" viewBox="0 0 72 96" aria-hidden="true">
                <path d="M40 2 L46 20" stroke="#6E655E" strokeWidth="4" strokeLinecap="round" />
                <path d="M8 20 H64 L56 92 H16 Z" fill={DRINK_COLORS[flavor.code]} />
                <path d="M8 20 H64 L62 34 H10 Z" fill="#ffffff" opacity="0.35" />
              </svg>
              <h3>{flavor.name}</h3>
              <div className="row-between">
                <span className="price">from {money(minDrink)}</span>
                <button
                  type="button"
                  className="btn btn-tint btn-icon"
                  aria-label={`Add ${flavor.name}`}
                  onClick={() => setDrink(flavor.code)}
                >
                  <Icon name="plus" />
                </button>
              </div>
            </article>
          ))}
        </div>
      </section>

      <section id="sides" aria-labelledby="sides-h" className="menu-section">
        <h2 id="sides-h" className="section-title">Garlic knots</h2>
        <article className="knots-card">
          <KnotsArt />
          <div className="knots-body">
            <h3>Garlic knots</h3>
            <p>Baked dough knots with garlic butter and herbs. {money(menu.garlicKnotsPrice)} each.</p>
            <div className="row-wrap">
              <div className="stepper" role="group" aria-label="Number of garlic knots">
                <button type="button" aria-label="Fewer knots" onClick={() => setKnots((k) => Math.max(1, k - 1))} disabled={knots <= 1}>
                  <Icon name="minus" />
                </button>
                <output aria-live="polite">{knots}</output>
                <button type="button" aria-label="More knots" onClick={() => setKnots((k) => Math.min(20, k + 1))} disabled={knots >= 20}>
                  <Icon name="plus" />
                </button>
              </div>
              <button
                type="button"
                className="btn btn-primary"
                disabled={pending}
                onClick={() => add({ kind: 'knots', quantity: knots }, `Garlic knots ×${knots}`)}
              >
                Add · {money(knots * menu.garlicKnotsPrice)}
              </button>
            </div>
          </div>
        </article>
      </section>

      {drink && (
        <DrinkDialog
          menu={menu}
          flavor={drink}
          pending={pending}
          onClose={() => setDrink(null)}
          onAdd={(size, label) => add({ kind: 'drink', size, flavor: drink }, label, () => setDrink(null))}
        />
      )}
    </>
  )
}

function SignatureCard({ pizza, menu, onAdd, disabled }: {
  pizza: SignatureOption
  menu: Menu
  onAdd: () => void
  disabled: boolean
}) {
  const size = menu.sizes.find((s) => s.code === pizza.size)?.name ?? pizza.size
  const crust = menu.crusts.find((c) => c.code === pizza.crust)?.name ?? pizza.crust
  const hasMeat = pizza.toppings.some((t) => t.category === 'MEAT')
  const veggie = pizza.toppings.filter((t) => t.category === 'REGULAR').length > 2
  return (
    <article className="pizza-card">
      <div className="pizza-card-art">
        <PizzaArt size={200} meat meatColor={hasMeat ? '#B5360F' : veggie ? '#3B3633' : '#E85C3A'} veggies />
      </div>
      <h3>{pizza.name}</h3>
      <p className="muted pizza-card-desc">
        {size}, {crust.toLowerCase()} crust. {pizza.toppings.map((t) => t.name).join(', ')}.
      </p>
      <div className="row-between">
        <span className="price-lg">{money(pizza.price)}</span>
        <div className="row-wrap tight">
          <Link to={`/build?signature=${pizza.key}`} className="btn btn-soft">Customize</Link>
          <button type="button" className="btn btn-tint" onClick={onAdd} disabled={disabled}>Add</button>
        </div>
      </div>
    </article>
  )
}

function KnotsArt() {
  return (
    <svg width="150" height="110" viewBox="0 0 150 110" aria-hidden="true">
      <ellipse cx="75" cy="92" rx="70" ry="14" fill="#EFD9A6" />
      <circle cx="45" cy="60" r="26" fill="#E2A257" />
      <path d="M30 55 q15 -18 30 0 q-15 18 -30 0" fill="none" stroke="#C98A3E" strokeWidth="5" />
      <circle cx="102" cy="60" r="26" fill="#E2A257" />
      <path d="M87 55 q15 -18 30 0 q-15 18 -30 0" fill="none" stroke="#C98A3E" strokeWidth="5" />
      <circle cx="74" cy="38" r="24" fill="#EAB066" />
      <path d="M60 34 q14 -16 28 0 q-14 16 -28 0" fill="none" stroke="#C98A3E" strokeWidth="5" />
      <circle cx="40" cy="50" r="2.5" fill="#5E8C3A" />
      <circle cx="80" cy="30" r="2.5" fill="#5E8C3A" />
      <circle cx="108" cy="66" r="2.5" fill="#5E8C3A" />
    </svg>
  )
}
