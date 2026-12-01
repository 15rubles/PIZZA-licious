import {
  api,
  useMe,
  type AddPizzaRequest,
  type DrinkFlavor,
  type DrinkSize,
  type Menu,
  type Order,
  type Receipt,
} from '@pizza/shared'
import { useMutation, useQuery, useQueryClient, type QueryClient } from '@tanstack/react-query'

export const keys = {
  menu: ['menu'] as const,
  mine: ['orders', 'mine'] as const,
  order: (id: number) => ['orders', id] as const,
  receipt: (id: number) => ['orders', id, 'receipt'] as const,
}

export function useMenu() {
  return useQuery({
    queryKey: keys.menu,
    queryFn: () => api.get<Menu>('/api/menu'),
    staleTime: Infinity,
  })
}

export function useMyOrders() {
  const me = useMe()
  return useQuery({
    queryKey: keys.mine,
    queryFn: () => api.get<Order[]>('/api/orders/mine'),
    enabled: me.data?.role === 'CUSTOMER',
  })
}

export function useCart(): { cart: Order | undefined; isPending: boolean } {
  const mine = useMyOrders()
  return { cart: mine.data?.find((o) => o.status === 'DRAFT'), isPending: mine.isPending }
}

export function useOrder(id: number) {
  return useQuery({
    queryKey: keys.order(id),
    queryFn: () => api.get<Order>(`/api/orders/${id}`),
  })
}

export function useReceipt(id: number, enabled: boolean) {
  return useQuery({
    queryKey: keys.receipt(id),
    queryFn: () => api.get<Receipt>(`/api/orders/${id}/receipt`),
    enabled,
    staleTime: Infinity,
  })
}

export function storeOrder(client: QueryClient, order: Order) {
  client.setQueryData(keys.order(order.id), order)
  client.setQueryData<Order[]>(keys.mine, (list) => {
    if (!list) return list
    const rest = list.filter((o) => o.id !== order.id)
    return [order, ...rest].sort((a, b) => b.createdAt.localeCompare(a.createdAt))
  })
}

let creatingDraft: Promise<Order> | null = null

async function ensureDraft(client: QueryClient): Promise<number> {
  const mine = await client.ensureQueryData({ queryKey: keys.mine, queryFn: () => api.get<Order[]>('/api/orders/mine') })
  const existing = mine.find((o) => o.status === 'DRAFT')
  if (existing) return existing.id
  creatingDraft ??= api.post<Order>('/api/orders').finally(() => {
    creatingDraft = null
  })
  const draft = await creatingDraft
  storeOrder(client, draft)
  return draft.id
}

export type AddItem =
  | { kind: 'pizza'; body: AddPizzaRequest }
  | { kind: 'drink'; size: DrinkSize; flavor: DrinkFlavor }
  | { kind: 'knots'; quantity: number }

export function useAddItem() {
  const client = useQueryClient()
  return useMutation({
    mutationFn: async (item: AddItem) => {
      const id = await ensureDraft(client)
      switch (item.kind) {
        case 'pizza':
          return api.post<Order>(`/api/orders/${id}/pizzas`, item.body)
        case 'drink':
          return api.post<Order>(`/api/orders/${id}/drinks`, { size: item.size, flavor: item.flavor })
        case 'knots':
          return api.post<Order>(`/api/orders/${id}/garlic-knots`, { quantity: item.quantity })
      }
    },
    onSuccess: (order) => storeOrder(client, order),
  })
}

export function useOrderAction<V>(run: (vars: V) => Promise<Order | undefined>) {
  const client = useQueryClient()
  return useMutation({
    mutationFn: run,
    onSuccess: (order) => {
      if (order) storeOrder(client, order)
      return client.invalidateQueries({ queryKey: keys.mine })
    },
  })
}

export const orderApi = {
  removeItem: ({ orderId, itemId }: { orderId: number; itemId: number }) =>
    api.del<Order>(`/api/orders/${orderId}/items/${itemId}`),
  applyPromo: ({ orderId, code }: { orderId: number; code: string }) =>
    api.post<Order>(`/api/orders/${orderId}/promo`, { code }),
  removePromo: (orderId: number) => api.del<Order>(`/api/orders/${orderId}/promo`),
  checkout: (orderId: number) => api.post<Order>(`/api/orders/${orderId}/checkout`),
  cancel: (orderId: number) => api.del<Order | undefined>(`/api/orders/${orderId}`),
}
