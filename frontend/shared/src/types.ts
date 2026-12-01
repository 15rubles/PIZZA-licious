export type Role = 'CUSTOMER' | 'EMPLOYEE'

export interface User {
  id: number
  email: string
  name: string
  role: Role
}

export type PizzaSize = 'PERSONAL' | 'MEDIUM' | 'LARGE'
export type CrustType = 'THIN' | 'REGULAR' | 'THICK' | 'CAULIFLOWER'
export type DrinkSize = 'SMALL' | 'MEDIUM' | 'LARGE'
export type DrinkFlavor = 'COLA' | 'DIET_COLA' | 'LEMONADE' | 'ICED_TEA' | 'ROOT_BEER'
export type ToppingCategory = 'MEAT' | 'CHEESE' | 'REGULAR' | 'SAUCE' | 'SIDE'
export type ItemType = 'PIZZA' | 'DRINK' | 'GARLIC_KNOTS'
export type OrderStatus = 'DRAFT' | 'PLACED' | 'PREPARING' | 'BAKING' | 'READY' | 'COMPLETED' | 'CANCELLED'

export interface Option<C extends string = string> {
  code: C
  name: string
}

export interface PricedOption<C extends string = string> extends Option<C> {
  price: number
}

export interface SizeOption extends Option<PizzaSize> {
  inches: number
  crustPrice: number
  stuffedCrustPrice: number
}

export interface ToppingOption {
  name: string
  premium: boolean
  price: Record<PizzaSize, number>
  priceWithExtra: Record<PizzaSize, number>
}

export interface ToppingRef {
  name: string
  category: ToppingCategory
  extra: boolean
}

export interface SignatureOption {
  key: string
  name: string
  size: PizzaSize
  crust: CrustType
  toppings: ToppingRef[]
  price: number
}

export interface Menu {
  sizes: SizeOption[]
  crusts: Option<CrustType>[]
  toppings: Record<ToppingCategory, ToppingOption[]>
  drinkSizes: PricedOption<DrinkSize>[]
  drinkFlavors: Option<DrinkFlavor>[]
  garlicKnotsPrice: number
  signaturePizzas: SignatureOption[]
}

export interface OrderItem {
  id: number
  type: ItemType
  name: string
  details: string[]
  price: number
}

export interface Discount {
  description: string
  amount: number
}

export interface StatusChange {
  from: OrderStatus | null
  to: OrderStatus
  changedBy: string | null
  changedAt: string
}

export interface Order {
  id: number
  status: OrderStatus
  version: number
  customerName?: string
  items: OrderItem[]
  subtotal: number
  discounts?: Discount[]
  discount?: number
  total: number
  promoCode?: string
  createdAt: string
  placedAt?: string
  receiptNumber?: string
  history?: StatusChange[]
}

export interface ToppingSelection {
  name: string
  extra: boolean
}

export interface AddPizzaRequest {
  signature?: string
  size?: PizzaSize
  crust?: CrustType
  stuffedCrust?: boolean
  toppings?: ToppingSelection[]
}

export interface Receipt {
  receiptNumber: string
  fileName: string
  createdAt: string
  text: string
}

export interface OrderUpdatedEvent {
  orderId: number
  status: OrderStatus
}
