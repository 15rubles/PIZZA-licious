import { errorMessage, Icon, money, type Order, type OrderItem } from '@pizza/shared'
import { useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router'
import { orderApi, useCart, useOrderAction } from '../data.ts'

export function CartPage() {
  const { cart, isPending } = useCart()

  if (isPending) return <p className="page-loading">Loading your order…</p>

  return (
    <main className="container two-col-page">
      {cart && cart.items.length > 0 ? <CartContents cart={cart} /> : <EmptyCart />}
    </main>
  )
}

function EmptyCart() {
  return (
    <section className="empty-state" aria-labelledby="order-h">
      <h1 id="order-h">Your order is empty</h1>
      <p className="muted">Add a pizza, or if you skip pizza, at least a drink or garlic knots.</p>
      <div className="row-wrap">
        <Link to="/build" className="btn btn-primary btn-lg">Build a pizza</Link>
        <Link to="/#drinks" className="btn btn-outline btn-lg">Drinks</Link>
        <Link to="/#sides" className="btn btn-outline btn-lg">Garlic knots</Link>
      </div>
    </section>
  )
}

function CartContents({ cart }: { cart: Order }) {
  const navigate = useNavigate()
  const removeItem = useOrderAction(orderApi.removeItem)
  const checkout = useOrderAction(orderApi.checkout)
  const cancel = useOrderAction(orderApi.cancel)
  const [confirmClear, setConfirmClear] = useState(false)

  const pizzas = cart.items.filter((i) => i.type === 'PIZZA').length
  const extras = cart.items.length - pizzas
  const valid = pizzas > 0 || extras > 0

  return (
    <>
      <section aria-labelledby="order-h" className="col-main stack">
        <div className="section-head">
          <h1 id="order-h" className="page-title">Your order</h1>
          <span className="muted">{cart.items.length} {cart.items.length === 1 ? 'item' : 'items'} · newest at the bottom</span>
        </div>

        {removeItem.isError && (
          <div className="alert alert-error" role="alert"><Icon name="alert" size={22} />{errorMessage(removeItem.error)}</div>
        )}

        <ol className="item-list">
          {cart.items.map((item, index) => (
            <CartItem
              key={item.id}
              item={item}
              position={index + 1}
              removing={removeItem.isPending && removeItem.variables?.itemId === item.id}
              onRemove={() => removeItem.mutate({ orderId: cart.id, itemId: item.id })}
            />
          ))}
        </ol>

        <div className="stack-sm">
          <h2 className="subsection-title">Add to your order</h2>
          <div className="row-wrap">
            <Link to="/build" className="btn btn-outline btn-lg">+ Pizza</Link>
            <Link to="/#drinks" className="btn btn-outline btn-lg">+ Drink</Link>
            <Link to="/#sides" className="btn btn-outline btn-lg">+ Garlic knots</Link>
          </div>
        </div>
      </section>

      <aside aria-labelledby="checkout-h" className="col-side panel stack">
        <h2 id="checkout-h" className="panel-title">Checkout</h2>
        <PromoForm cart={cart} />
        <Totals order={cart} />

        {checkout.isError && (
          <div className="alert alert-error" role="alert"><Icon name="alert" size={22} />{errorMessage(checkout.error)}</div>
        )}
        <button
          type="button"
          className="btn btn-primary btn-xl btn-block"
          disabled={!valid || checkout.isPending}
          onClick={() => checkout.mutate(cart.id, { onSuccess: (order) => navigate(`/orders/${order!.id}`) })}
        >
          {checkout.isPending ? 'Placing order…' : `Place order · ${money(cart.total)}`}
        </button>

        {confirmClear ? (
          <div className="confirm-row" role="group" aria-label="Confirm clearing the order">
            <span>Delete this order?</span>
            <button
              type="button"
              className="btn btn-danger-outline"
              disabled={cancel.isPending}
              onClick={() => cancel.mutate(cart.id, { onSuccess: () => navigate('/') })}
            >
              Yes, delete
            </button>
            <button type="button" className="btn btn-soft" onClick={() => setConfirmClear(false)}>Keep it</button>
          </div>
        ) : (
          <button type="button" className="btn btn-soft btn-block" onClick={() => setConfirmClear(true)}>
            Cancel order
          </button>
        )}
        <p className="fine-print">
          Prices come from the kitchen's menu and are checked again by the server.
          You'll get a receipt you can download after placing the order.
        </p>
      </aside>
    </>
  )
}

const ITEM_STYLE: Record<OrderItem['type'], { label: string; className: string; icon: string }> = {
  PIZZA: { label: 'Pizza', className: 'thumb-pizza', icon: 'M12 2L2 19c6 3 14 3 20 0L12 2zM9 12h.01M14 15h.01M11 16h.01' },
  DRINK: { label: 'Drink', className: 'thumb-drink', icon: 'M6 6h12l-1.5 15h-9L6 6zM13 6l1.5-4M6 10h12' },
  GARLIC_KNOTS: { label: 'Garlic knots', className: 'thumb-knots', icon: 'M7 10a4 4 0 1 1 5 4 4 4 0 1 1 5 -4M5 19h14' },
}

function CartItem({ item, position, onRemove, removing }: {
  item: OrderItem
  position: number
  onRemove: () => void
  removing: boolean
}) {
  const style = ITEM_STYLE[item.type]
  return (
    <li className="item-card">
      <div className={'item-thumb ' + style.className} aria-hidden="true">
        <svg width="56" height="56" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.6" strokeLinecap="round" strokeLinejoin="round">
          <path d={style.icon} />
        </svg>
      </div>
      <div className="item-body">
        <span className="item-kicker">#{position} · {style.label}</span>
        <h3 className="item-name">{item.name}</h3>
        {item.details.map((line) => <span key={line} className="item-detail">{line}</span>)}
      </div>
      <div className="item-side">
        <span className="price">{money(item.price)}</span>
        <button type="button" className="btn btn-soft" onClick={onRemove} disabled={removing} aria-label={`Remove ${item.name}`}>
          {removing ? 'Removing…' : 'Remove'}
        </button>
      </div>
    </li>
  )
}

function PromoForm({ cart }: { cart: Order }) {
  const [code, setCode] = useState('')
  const apply = useOrderAction(orderApi.applyPromo)
  const remove = useOrderAction(orderApi.removePromo)

  function submit(e: FormEvent) {
    e.preventDefault()
    if (code.trim()) apply.mutate({ orderId: cart.id, code: code.trim() }, { onSuccess: () => setCode('') })
  }

  if (cart.promoCode) {
    return (
      <div className="promo-applied">
        <span><strong>{cart.promoCode}</strong> applied</span>
        <button type="button" className="btn btn-soft" onClick={() => remove.mutate(cart.id)} disabled={remove.isPending}>
          Remove
        </button>
      </div>
    )
  }

  return (
    <form className="field" onSubmit={submit} noValidate>
      <label htmlFor="promo">Promo code</label>
      <div className="row-input">
        <input
          id="promo"
          className="input"
          value={code}
          onChange={(e) => setCode(e.target.value.toUpperCase())}
          placeholder="e.g. PIZZA10"
          autoComplete="off"
          aria-invalid={apply.isError}
          aria-describedby={apply.isError ? 'promo-error' : undefined}
        />
        <button type="submit" className="btn btn-dark btn-lg" disabled={apply.isPending || !code.trim()}>Apply</button>
      </div>
      {apply.isError && <span id="promo-error" className="field-error">{errorMessage(apply.error)}</span>}
    </form>
  )
}

export function Totals({ order, paid = false }: { order: Order; paid?: boolean }) {
  return (
    <dl className="totals">
      <div><dt>Subtotal</dt><dd>{money(order.subtotal)}</dd></div>
      {order.discounts?.map((d) => (
        <div key={d.description} className="discount"><dt>{d.description}</dt><dd>−{money(d.amount)}</dd></div>
      ))}
      <div className="grand"><dt>{paid ? 'Total paid' : 'Total'}</dt><dd>{money(order.total)}</dd></div>
    </dl>
  )
}
