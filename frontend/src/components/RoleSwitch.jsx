import { Link } from 'react-router-dom';
import { Headphones, MessageCircle } from 'lucide-react';

/**
 * The "I want to talk | I want to listen" switch at the top of the login and sign-up pages.
 *
 * @param {object} props
 * @param {'login' | 'signup'} props.mode - Which pair of pages to switch between.
 * @param {boolean} props.asListener - Whether the companion side is the current one.
 * @returns {import('react').ReactElement} The switch.
 */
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
