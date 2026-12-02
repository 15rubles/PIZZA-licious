import type { Order } from '@pizza/shared'
import { describe, expect, it } from 'vitest'
import { groupByStatus, isActive, splitExtras } from './board.ts'

const order = (id: number, status: Order['status'], placedAt: string): Order => ({
  id, status, version: 0, items: [], subtotal: 0, total: 0, createdAt: placedAt, placedAt,
})

describe('groupByStatus', () => {
  it('puts each order in its column, oldest first', () => {
    const groups = groupByStatus([
      order(3, 'PLACED', '2026-12-02T18:10:00Z'),
      order(1, 'PLACED', '2026-12-02T18:00:00Z'),
      order(2, 'BAKING', '2026-12-02T18:05:00Z'),
    ])
    expect(groups.PLACED.map((o) => o.id)).toEqual([1, 3])
    expect(groups.BAKING.map((o) => o.id)).toEqual([2])
    expect(groups.PREPARING).toEqual([])
  })

  it('ignores finished orders', () => {
    const groups = groupByStatus([order(1, 'COMPLETED', '2026-12-02T18:00:00Z'), order(2, 'CANCELLED', '2026-12-02T18:00:00Z')])
    expect(Object.values(groups).flat()).toEqual([])
  })
})

describe('isActive', () => {
  it('is true only for statuses shown on the board', () => {
    expect(isActive('PLACED')).toBe(true)
    expect(isActive('READY')).toBe(true)
    expect(isActive('DRAFT')).toBe(false)
    expect(isActive('COMPLETED')).toBe(false)
  })
})

describe('splitExtras', () => {
  it('marks extra portions', () => {
    expect(splitExtras('Meats: pepperoni (extra), bacon')).toEqual([
      { text: 'Meats: ', extra: false },
      { text: 'pepperoni', extra: true },
      { text: ', bacon', extra: false },
    ])
  })

  it('handles several extras and multi-word names', () => {
    const parts = splitExtras('Cheese: goat cheese (extra), feta (extra)')
    expect(parts.filter((p) => p.extra).map((p) => p.text)).toEqual(['goat cheese', 'feta'])
  })

  it('leaves lines without extras alone', () => {
    expect(splitExtras('Large 16", Thick crust')).toEqual([{ text: 'Large 16", Thick crust', extra: false }])
  })
})
