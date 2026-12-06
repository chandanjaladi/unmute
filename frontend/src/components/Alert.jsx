import { CircleAlert, CircleCheck, Info } from 'lucide-react';

const ICONS = { error: CircleAlert, success: CircleCheck, info: Info };

export default function Alert({ tone = 'info', children }) {
  const Icon = ICONS[tone];
  return (
    <div className={`alert alert--${tone}`} role={tone === 'error' ? 'alert' : 'status'}>
      <Icon size={18} aria-hidden="true" />
      <span>{children}</span>
    </div>
  );
}
