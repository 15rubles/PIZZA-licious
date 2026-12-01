import type { ReactNode } from 'react'

export function LogoMark({ size = 44, light = false }: { size?: number; light?: boolean }) {
  return (
    <svg width={size} height={size} viewBox="0 0 44 44" aria-hidden="true">
      <circle cx="22" cy="22" r="21" fill={light ? '#ffffff' : '#D2401A'} />
      <path d="M22 9 L34 31 Q22 36 10 31 Z" fill="#F6D58A" />
      <circle cx="20" cy="22" r="2.6" fill="#B5360F" />
      <circle cx="25" cy="27" r="2.6" fill="#B5360F" />
      <circle cx="18" cy="29" r="2.2" fill="#B5360F" />
    </svg>
  )
}

export interface PizzaArtProps {
  size?: number
  crust?: 'THIN' | 'REGULAR' | 'THICK' | 'CAULIFLOWER'
  cheese?: boolean
  meat?: boolean
  veggies?: boolean
  stuffed?: boolean
  meatColor?: string
  label?: string
}

const MEAT_SPOTS: Array<[number, number]> = [[66, 66], [130, 60], [150, 112], [108, 146], [60, 128], [102, 100]]

export function PizzaArt({
  size = 200,
  crust = 'REGULAR',
  cheese = true,
  meat = false,
  veggies = false,
  stuffed = false,
  meatColor = '#B5360F',
  label,
}: PizzaArtProps) {
  const sauceR = crust === 'THICK' ? 76 : crust === 'THIN' ? 88 : 82
  const cheeseR = sauceR - 4
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 200 200"
      role={label ? 'img' : undefined}
      aria-label={label}
      aria-hidden={label ? undefined : true}
      className="pizza-art"
    >
      <circle cx="100" cy="100" r="96" fill={crust === 'CAULIFLOWER' ? '#E8D9A8' : '#E2A257'} />
      <circle cx="100" cy="100" r={sauceR} fill="#C9421E" />
      {cheese && <circle cx="100" cy="100" r={cheeseR} fill="#F6D58A" />}
      {stuffed && <circle cx="100" cy="100" r="91" fill="none" stroke="#F6D58A" strokeWidth="5" strokeDasharray="10 7" />}
      {meat && MEAT_SPOTS.map(([x, y]) => <circle key={`${x}-${y}`} cx={x} cy={y} r="12" fill={meatColor} />)}
      {veggies && (
        <g>
          <ellipse cx="88" cy="76" rx="10" ry="5" fill="#4E9A3A" transform="rotate(-30 88 76)" />
          <ellipse cx="132" cy="90" rx="10" ry="5" fill="#4E9A3A" transform="rotate(50 132 90)" />
          <ellipse cx="84" cy="124" rx="10" ry="5" fill="#4E9A3A" transform="rotate(20 84 124)" />
          <circle cx="128" cy="132" r="6" fill="#3B3633" />
          <circle cx="72" cy="98" r="6" fill="#3B3633" />
        </g>
      )}
    </svg>
  )
}

export function Icon({ name, size = 20 }: { name: IconName; size?: number }) {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="2.2"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
    >
      {ICONS[name]}
    </svg>
  )
}

export type IconName = 'back' | 'close' | 'plus' | 'minus' | 'receipt' | 'download' | 'check' | 'alert' | 'clock' | 'warning'

const ICONS: Record<IconName, ReactNode> = {
  back: <path d="M15 18l-6-6 6-6" />,
  close: <path d="M6 6l12 12M18 6L6 18" />,
  plus: <path d="M12 5v14M5 12h14" />,
  minus: <path d="M5 12h14" />,
  receipt: <><path d="M6 2h12v20l-3-2-3 2-3-2-3 2z" /><path d="M9 7h6M9 11h6M9 15h4" /></>,
  download: <path d="M12 3v12M7 10l5 5 5-5M5 21h14" />,
  check: <path d="M5 12l5 5 9-10" />,
  alert: <><circle cx="12" cy="12" r="10" /><path d="M12 7v6M12 17h.01" /></>,
  clock: <><circle cx="12" cy="13" r="8" /><path d="M12 9v4l2 2M10 2h4" /></>,
  warning: <><path d="M12 3l10 18H2z" /><path d="M12 10v5M12 18h.01" /></>,
}
