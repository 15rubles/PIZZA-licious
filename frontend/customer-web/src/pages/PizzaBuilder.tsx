import {
  capitalize,
  errorMessage,
  Icon,
  money,
  PizzaArt,
  useMe,
  useToast,
  type Menu,
  type ToppingCategory,
  type ToppingOption,
} from '@pizza/shared'
import { useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router'
import { Dialog } from '../components/Dialog.tsx'
import { useAddItem, useMenu } from '../data.ts'
import { EMPTY_PIZZA, estimatePizzaPrice, findTopping, pizzaFromSignature, type PizzaDraft } from '../pricing.ts'

export function PizzaBuilder() {
  const menu = useMenu()
  const navigate = useNavigate()
  const close = () => navigate('/', { replace: true })

  if (!menu.data) {
    return (
      <Dialog labelledBy="builder-h" onClose={close} className="builder-dialog">
        <p id="builder-h" className="page-loading">{menu.isError ? errorMessage(menu.error) : 'Loading…'}</p>
      </Dialog>
    )
  }
  return <Wizard menu={menu.data} onClose={close} />
}

type Step =
  | { kind: 'crust' | 'size' | 'stuffed'; label: string; hint: string }
  | { kind: 'toppings'; label: string; hint: string; categories: ToppingCategory[]; extra: boolean }

const STEPS: Step[] = [
  { kind: 'crust', label: 'Crust', hint: 'pick one' },
  { kind: 'size', label: 'Size', hint: 'pick one' },
  { kind: 'toppings', label: 'Meats', hint: 'premium, priced by size', categories: ['MEAT'], extra: true },
  { kind: 'toppings', label: 'Cheese', hint: 'premium, priced by size', categories: ['CHEESE'], extra: true },
  { kind: 'toppings', label: 'Toppings', hint: 'always free, extra too', categories: ['REGULAR'], extra: true },
  { kind: 'toppings', label: 'Sauces & sides', hint: 'always free', categories: ['SAUCE', 'SIDE'], extra: false },
  { kind: 'stuffed', label: 'Stuffed crust', hint: 'optional' },
]

function Wizard({ menu, onClose }: { menu: Menu; onClose: () => void }) {
  const [params] = useSearchParams()
  const signatureKey = params.get('signature')
  const signature = menu.signaturePizzas.find((s) => s.key === signatureKey)
  const [pizza, setPizza] = useState<PizzaDraft>(() =>
    (signatureKey && pizzaFromSignature(menu, signatureKey)) || EMPTY_PIZZA)
  const [step, setStep] = useState(0)
  const add = useAddItem()
  const me = useMe()
  const toast = useToast()
  const navigate = useNavigate()

  const current = STEPS[step]
  const isLast = step === STEPS.length - 1
  const size = menu.sizes.find((s) => s.code === pizza.size)!
  const crustName = menu.crusts.find((c) => c.code === pizza.crust)?.name ?? pizza.crust
  const price = estimatePizzaPrice(menu, pizza)
  const chosen = Object.entries(pizza.toppings)
  const inCategory = (category: ToppingCategory) => chosen.some(([name]) => findTopping(menu, name)?.category === category)
  const title = signature ? `Customize your ${signature.name}` : 'Build your own pizza'

  function toggleTopping(name: string) {
    setPizza((p) => {
      const toppings = { ...p.toppings }
      if (name in toppings) delete toppings[name]
      else toppings[name] = false
      return { ...p, toppings }
    })
  }

  function toggleExtra(name: string) {
    setPizza((p) => ({ ...p, toppings: { ...p.toppings, [name]: !p.toppings[name] } }))
  }

  function submit() {
    const toppings = chosen.map(([name, extra]) => ({ name, extra }))
    add.mutate(
      {
        kind: 'pizza',
        body: {
          signature: signature?.key,
          size: pizza.size,
          crust: pizza.crust,
          stuffedCrust: pizza.stuffedCrust,
          toppings,
        },
      },
      {
        onSuccess: () => {
          toast(<><strong>{signature?.name ?? 'Your pizza'}</strong> added to your order.</>)
          navigate('/order')
        },
      },
    )
  }

  return (
    <Dialog labelledBy="builder-h" onClose={onClose} className="builder-dialog">
      <div className="builder">
        <aside className="builder-preview" aria-label="Your pizza">
          <div className="builder-art">
            <PizzaArt
              size={{ PERSONAL: 240, MEDIUM: 300, LARGE: 360 }[pizza.size]}
              crust={pizza.crust}
              cheese={inCategory('CHEESE')}
              meat={inCategory('MEAT')}
              veggies={inCategory('REGULAR')}
              stuffed={pizza.stuffedCrust}
              label={`Preview: ${size.name} ${crustName.toLowerCase()} crust pizza`}
            />
          </div>
          <div className="builder-summary">
            <span className="eyebrow muted-eyebrow">Your pizza</span>
            <strong>{size.name} · {crustName} crust{pizza.stuffedCrust ? ' · stuffed' : ''}</strong>
            <span className="muted">
              {chosen.length
                ? chosen.map(([name, extra]) => name + (extra ? ' (extra)' : '')).join(', ')
                : 'No toppings yet'}
            </span>
          </div>
        </aside>

        <div className="builder-main">
          <div className="builder-head">
            <div>
              <h2 id="builder-h">{title}</h2>
              <p className="muted">Step {step + 1} of {STEPS.length} · {current.label}, {current.hint}</p>
            </div>
            <button type="button" className="btn btn-soft btn-icon" aria-label="Close" onClick={onClose}>
              <Icon name="close" />
            </button>
          </div>

          <nav aria-label="Steps" className="builder-steps">
            {STEPS.map((s, i) => (
              <button
                key={s.label}
                type="button"
                className={'step-pill' + (i === step ? ' current' : i < step ? ' done' : '')}
                aria-current={i === step ? 'step' : undefined}
                onClick={() => setStep(i)}
              >
                {i + 1}. {s.label}
              </button>
            ))}
          </nav>

          <div className="builder-options">
            {current.kind === 'crust' && (
              <ChoiceGrid
                legend="Crust"
                options={menu.crusts.map((c) => ({ value: c.code, label: c.name, price: 'Included' }))}
                value={pizza.crust}
                onChange={(crust) => setPizza((p) => ({ ...p, crust }))}
              />
            )}
            {current.kind === 'size' && (
              <ChoiceGrid
                legend="Size"
                options={menu.sizes.map((s) => ({ value: s.code, label: s.name, price: money(s.crustPrice) }))}
                value={pizza.size}
                onChange={(sizeCode) => setPizza((p) => ({ ...p, size: sizeCode }))}
              />
            )}
            {current.kind === 'stuffed' && (
              <ChoiceGrid
                legend="Stuffed crust"
                options={[
                  { value: 'no', label: 'No, thanks', price: 'Included' },
                  { value: 'yes', label: 'Stuffed crust', price: '+' + money(size.stuffedCrustPrice) },
                ]}
                value={pizza.stuffedCrust ? 'yes' : 'no'}
                onChange={(v) => setPizza((p) => ({ ...p, stuffedCrust: v === 'yes' }))}
              />
            )}
            {current.kind === 'toppings' && (
              <fieldset className="option-grid">
                <legend className="visually-hidden">{current.label}</legend>
                {current.categories.flatMap((c) => menu.toppings[c]).map((t) => (
                  <ToppingCard
                    key={t.name}
                    topping={t}
                    pizza={pizza}
                    allowExtra={current.extra}
                    onToggle={() => toggleTopping(t.name)}
                    onToggleExtra={() => toggleExtra(t.name)}
                  />
                ))}
              </fieldset>
            )}
          </div>

          {add.isError && (
            <div className="alert alert-error builder-error" role="alert">
              <Icon name="alert" size={22} />
              <span>{me.data ? errorMessage(add.error) : 'Please sign in first.'}</span>
            </div>
          )}

          <div className="builder-footer">
            {step > 0 && (
              <button type="button" className="btn btn-soft btn-lg" onClick={() => setStep(step - 1)}>Back</button>
            )}
            <div className="builder-total">
              <span className="muted">Pizza total</span>
              <span className="price-xl" aria-live="polite">{money(price)}</span>
            </div>
            {isLast ? (
              <button type="button" className="btn btn-primary btn-lg" onClick={submit} disabled={add.isPending}>
                {add.isPending ? 'Adding…' : 'Add to order'}
              </button>
            ) : (
              <button type="button" className="btn btn-primary btn-lg" onClick={() => setStep(step + 1)}>
                Next: {STEPS[step + 1].label}
              </button>
            )}
          </div>
        </div>
      </div>
    </Dialog>
  )
}

function ChoiceGrid<V extends string>({ legend, options, value, onChange }: {
  legend: string
  options: Array<{ value: V; label: string; price: string }>
  value: V
  onChange: (value: V) => void
}) {
  return (
    <fieldset className="option-grid">
      <legend className="visually-hidden">{legend}</legend>
      {options.map((o) => (
        <label key={o.value} className={'option-card' + (o.value === value ? ' selected' : '')}>
          <input
            type="radio"
            name={legend}
            value={o.value}
            checked={o.value === value}
            onChange={() => onChange(o.value)}
            className="visually-hidden"
          />
          <span className="option-name">{o.label}</span>
          <span className="option-price">{o.price}</span>
        </label>
      ))}
    </fieldset>
  )
}

function ToppingCard({ topping, pizza, allowExtra, onToggle, onToggleExtra }: {
  topping: ToppingOption
  pizza: PizzaDraft
  allowExtra: boolean
  onToggle: () => void
  onToggleExtra: () => void
}) {
  const on = topping.name in pizza.toppings
  const extra = pizza.toppings[topping.name] === true
  const base = topping.price[pizza.size]
  const extraCost = topping.priceWithExtra[pizza.size] - base
  return (
    <div className={'option-card' + (on ? ' selected' : '')}>
      <label className="option-check">
        <input type="checkbox" checked={on} onChange={onToggle} className="visually-hidden" />
        <span className="option-name">{capitalize(topping.name)}</span>
        <span className="option-price">{topping.premium ? '+' + money(base) : 'Free'}</span>
      </label>
      {on && allowExtra && (
        <button
          type="button"
          className={'extra-toggle' + (extra ? ' on' : '')}
          aria-pressed={extra}
          onClick={onToggleExtra}
        >
          {extra ? 'Extra added' : 'Add extra'}{extraCost > 0 ? ` · +${money(extraCost)}` : ''}
        </button>
      )}
    </div>
  )
}
