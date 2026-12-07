import { CircleAlert, CircleCheck, Info } from 'lucide-react';

const ICONS = { error: CircleAlert, success: CircleCheck, info: Info };

/**
 * A short message in a tinted box with an icon. Errors are announced to screen readers straight away.
 *
 * @param {object} props
 * @param {'info' | 'success' | 'error'} [props.tone='info'] - How it looks and how urgently it's announced.
 * @param {import('react').ReactNode} props.children - The message.
 * @returns {import('react').ReactElement} The message box.
 */
export default function Alert({ tone = 'info', children }) {
  const Icon = ICONS[tone];
  return (
    <div className={`alert alert--${tone}`} role={tone === 'error' ? 'alert' : 'status'}>
      <Icon size={18} aria-hidden="true" />
      <span>{children}</span>
    </div>
  );
}
