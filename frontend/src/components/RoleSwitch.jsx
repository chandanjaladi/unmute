import { Link } from 'react-router-dom';
import { Headphones, MessageCircle } from 'lucide-react';

// "I want to talk | I want to listen" toggle at the top of the login and sign-up pages.
export default function RoleSwitch({ mode, asListener }) {
  const talkPath = mode === 'login' ? '/login' : '/signup';
  const listenPath = mode === 'login' ? '/listener-login' : '/listener-signup';
  return (
    <nav className="segmented" aria-label="Account type">
      <Link to={talkPath} replace className="segmented__option" aria-current={asListener ? undefined : 'page'}>
        <MessageCircle size={16} aria-hidden="true" />
        I want to talk
      </Link>
      <Link to={listenPath} replace className="segmented__option" aria-current={asListener ? 'page' : undefined}>
        <Headphones size={16} aria-hidden="true" />
        I want to listen
      </Link>
    </nav>
  );
}
