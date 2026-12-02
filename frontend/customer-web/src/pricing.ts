import type { CrustType, Menu, PizzaSize, ToppingCategory, ToppingOption } from '@pizza/shared'

export interface PizzaDraft {
  size: PizzaSize
  crust: CrustType
  stuffedCrust: boolean
  toppings: Record<string, boolean>
}

export const EMPTY_PIZZA: PizzaDraft = { size: 'MEDIUM', crust: 'REGULAR', stuffedCrust: false, toppings: {} }

export function findTopping(menu: Menu, name: string): { option: ToppingOption; category: ToppingCategory } | null {
  for (const [category, options] of Object.entries(menu.toppings) as Array<[ToppingCategory, ToppingOption[]]>) {
    const option = options.find((o) => o.name === name)
    if (option) return { option, category }
  }
  return null
}

export function estimatePizzaPrice(menu: Menu, pizza: PizzaDraft): number {
  const size = menu.sizes.find((s) => s.code === pizza.size)
  if (!size) return 0
  let cents = toCents(size.crustPrice)
  if (pizza.stuffedCrust) cents += toCents(size.stuffedCrustPrice)
  for (const [name, extra] of Object.entries(pizza.toppings)) {
    const found = findTopping(menu, name)
    if (!found) continue
    cents += toCents((extra ? found.option.priceWithExtra : found.option.price)[pizza.size])
  }
  return cents / 100
}

function toCents(amount: number | undefined): number {
  return Math.round((amount ?? 0) * 100)
}

export function pizzaFromSignature(menu: Menu, key: string): PizzaDraft | null {
  const signature = menu.signaturePizzas.find((s) => s.key === key)
  if (!signature) return null
  return {
    size: signature.size,
    crust: signature.crust,
    stuffedCrust: false,
    toppings: Object.fromEntries(signature.toppings.map((t) => [t.name, t.extra])),
  }
}
