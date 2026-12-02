import { errorMessage, formatDateTime, money, STATUS_LABEL, type Order } from '@pizza/shared'
import { Link, useNavigate } from 'react-router'
import { useMyOrders } from '../data.ts'

export function OrdersPage() {
  return (
    <main className="container stack page-pad">
      <h1 className="page-title">My orders</h1>
      <OrdersTable />
    </main>
  )
}

function summarize(order: Order): string {
  const pizzas = order.items.filter((i) => i.type === 'PIZZA')
  const others = order.items.filter((i) => i.type !== 'PIZZA').map((i) => i.name)
  const pizzaText = pizzas.length === 1 ? pizzas[0].name : pizzas.length > 1 ? `${pizzas.length} pizzas` : ''
  return [pizzaText, ...others].filter(Boolean).join(', ')
}

export function OrdersTable({ highlight }: { highlight?: number }) {
  const mine = useMyOrders()
  const navigate = useNavigate()
  const orders = mine.data?.filter((o) => o.status !== 'DRAFT') ?? []

  if (mine.isPending) return <p className="muted">Loading…</p>
  if (mine.isError) return <div className="alert alert-error" role="alert">{errorMessage(mine.error)}</div>
  if (orders.length === 0) {
    return (
      <div className="panel empty-panel">
        <p className="muted">No orders yet.</p>
        <Link to="/" className="btn btn-primary">Order something</Link>
      </div>
    )
  }

  return (
    <div className="table-box">
      <table className="orders-table">
        <thead>
          <tr>
            <th scope="col">Order</th>
            <th scope="col">Date</th>
            <th scope="col">Items</th>
            <th scope="col">Total</th>
            <th scope="col">Status</th>
          </tr>
        </thead>
        <tbody>
          {orders.map((order) => (
            <tr
              key={order.id}
              className={order.id === highlight ? 'highlight' : undefined}
              onClick={() => navigate(`/orders/${order.id}`)}
            >
              <td><Link to={`/orders/${order.id}`} className="strong">#{order.id}</Link></td>
              <td>{formatDateTime(order.placedAt ?? order.createdAt)}</td>
              <td>{summarize(order)}</td>
              <td className="strong">{money(order.total)}</td>
              <td><span className={'badge status-' + order.status}>{STATUS_LABEL[order.status]}</span></td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
