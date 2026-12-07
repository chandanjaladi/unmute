// The two-column frame every page uses on wide screens (except the session screens, which stay
// narrow on purpose so there's nothing but the timer). `aside` is the left column: heading and
// context. `children` is the right column: the thing you act on. On phones they stack.
export default function SplitPage({ aside, children, variant }) {
  return (
    <div className={`split${variant ? ` split--${variant}` : ''}`}>
      <div className="split__intro">{aside}</div>
      <div className="split__main">{children}</div>
    </div>
  );
}

// A few short, reassuring points beside a form. Desktop only: phones get straight to the form.
export function Points({ items }) {
  return (
    <ul className="promises">
      {items.map(({ Icon, title, text }) => (
        <li key={title}>
          <span className="promises__icon"><Icon size={20} aria-hidden="true" /></span>
          <span>
            <strong>{title}</strong>
            {text}
          </span>
        </li>
      ))}
    </ul>
  );
}
