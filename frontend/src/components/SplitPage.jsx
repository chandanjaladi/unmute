/**
 * The two-column frame every page uses on wide screens (except the session screens, which stay narrow
 * on purpose so there's nothing but the timer). On phones the columns stack.
 *
 * @param {object} props
 * @param {import('react').ReactNode} props.aside - The left column: heading and context.
 * @param {import('react').ReactNode} props.children - The right column: the thing you act on.
 * @param {string} [props.variant] - A layout variant, such as 'history', for page-specific column widths.
 * @returns {import('react').ReactElement} The two columns.
 */
export default function SplitPage({ aside, children, variant }) {
  return (
    <div className={`split${variant ? ` split--${variant}` : ''}`}>
      <div className="split__intro">{aside}</div>
      <div className="split__main">{children}</div>
    </div>
  );
}

/**
 * A few short, reassuring points beside a form. Shown on desktop only; phones get straight to the form.
 *
 * @param {object} props
 * @param {{Icon: import('react').ComponentType, title: string, text: string}[]} props.items - The points.
 * @returns {import('react').ReactElement} The list.
 */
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
