import { Link } from 'react-router-dom';
import { Headphones, MessageCircle } from 'lucide-react';

// Speaker | Listener toggle at the top of the login and sign-up pages.
export default function RoleSwitch({ mode, asListener }) {
  const speakerPath = mode === 'login' ? '/login' : '/signup';
  const listenerPath = mode === 'login' ? '/listener-login' : '/listener-signup';
  return (
    <nav className="segmented" aria-label="Account type">
      <Link to={speakerPath} replace className="segmented__option" aria-current={asListener ? undefined : 'page'}>
        <MessageCircle size={16} aria-hidden="true" />
        Speaker
      </Link>
      <Link to={listenerPath} replace className="segmented__option" aria-current={asListener ? 'page' : undefined}>
        <Headphones size={16} aria-hidden="true" />
        Listener
      </Link>
    </nav>
  );
}
