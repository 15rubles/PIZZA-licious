import type { Menu, ToppingOption } from '@pizza/shared'
import { describe, expect, it } from 'vitest'
import { EMPTY_PIZZA, estimatePizzaPrice, pizzaFromSignature } from './pricing.ts'

const meat = (name: string): ToppingOption => ({
  name, premium: true,
  price: { PERSONAL: 1, MEDIUM: 2, LARGE: 3 },
  priceWithExtra: { PERSONAL: 1.5, MEDIUM: 3, LARGE: 4.5 },
})
const cheese = (name: string): ToppingOption => ({
  name, premium: true,
  price: { PERSONAL: 0.75, MEDIUM: 1.5, LARGE: 2.25 },
  priceWithExtra: { PERSONAL: 1.05, MEDIUM: 2.1, LARGE: 3.15 },
})
const free = (name: string): ToppingOption => ({
  name, premium: false,
  price: { PERSONAL: 0, MEDIUM: 0, LARGE: 0 },
  priceWithExtra: { PERSONAL: 0, MEDIUM: 0, LARGE: 0 },
})

const menu: Menu = {
  sizes: [
    { code: 'PERSONAL', name: 'Personal 8"', inches: 8, crustPrice: 8.5, stuffedCrustPrice: 2 },
    { code: 'MEDIUM', name: 'Medium 12"', inches: 12, crustPrice: 12, stuffedCrustPrice: 3 },
    { code: 'LARGE', name: 'Large 16"', inches: 16, crustPrice: 16.5, stuffedCrustPrice: 4 },
  ],
  crusts: [{ code: 'REGULAR', name: 'Regular' }],
  toppings: {
    MEAT: [meat('pepperoni'), meat('bacon')],
    CHEESE: [cheese('mozzarella')],
    REGULAR: [free('mushrooms'), free('basil'), free('tomatoes')],
    SAUCE: [free('marinara')],
    SIDE: [],
  },
  drinkSizes: [],
  drinkFlavors: [],
  garlicKnotsPrice: 1.5,
  signaturePizzas: [{
    key: 'margherita', name: 'Margherita', size: 'MEDIUM', crust: 'REGULAR', price: 13.5,
    toppings: [
      { name: 'mozzarella', category: 'CHEESE', extra: false },
      { name: 'tomatoes', category: 'REGULAR', extra: false },
      { name: 'basil', category: 'REGULAR', extra: false },
      { name: 'marinara', category: 'SAUCE', extra: false },
    ],
  }],
}

describe('estimatePizzaPrice', () => {
  it.each([
    ['PERSONAL', 8.5],
    ['MEDIUM', 12],
    ['LARGE', 16.5],
  ] as const)('plain %s pizza costs the crust price', (size, price) => {
    expect(estimatePizzaPrice(menu, { ...EMPTY_PIZZA, size })).toBe(price)
  })

  it('adds premium toppings by size and regular toppings for free', () => {
    const pizza = { ...EMPTY_PIZZA, size: 'LARGE' as const, toppings: { pepperoni: false, mozzarella: false, mushrooms: true } }
    expect(estimatePizzaPrice(menu, pizza)).toBe(16.5 + 3 + 2.25)
  })

  it('charges the extra portion for premium toppings', () => {
    const pizza = { ...EMPTY_PIZZA, size: 'PERSONAL' as const, toppings: { pepperoni: true, mozzarella: true } }
    expect(estimatePizzaPrice(menu, pizza)).toBe(8.5 + 1.5 + 1.05)
  })

  it('adds stuffed crust by size', () => {
    expect(estimatePizzaPrice(menu, { ...EMPTY_PIZZA, size: 'LARGE', stuffedCrust: true })).toBe(20.5)
  })

  it('does not drift with float maths', () => {
    const pizza = { ...EMPTY_PIZZA, size: 'PERSONAL' as const, toppings: { mozzarella: true, pepperoni: false, bacon: false } }
    expect(estimatePizzaPrice(menu, pizza)).toBe(11.55)
  })
})

describe('pizzaFromSignature', () => {
  it('prices a Margherita the same as the backend', () => {
    const pizza = pizzaFromSignature(menu, 'margherita')
    expect(pizza).not.toBeNull()
    expect(estimatePizzaPrice(menu, pizza!)).toBe(13.5)
  })

  it('returns null for an unknown signature', () => {
    expect(pizzaFromSignature(menu, 'hawaiian')).toBeNull()
  })
})
