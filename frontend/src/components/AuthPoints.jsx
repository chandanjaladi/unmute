import { Clock, Headphones, Heart, History, LifeBuoy, ShieldCheck } from 'lucide-react';
import { Points } from './SplitPage';

const TALK = [
  { Icon: ShieldCheck, title: 'Private by design', text: 'Companions only see the name you choose for a session, or “Anonymous”.' },
  { Icon: History, title: 'Your sessions, kept for you', text: 'See past sessions and talk to the same companion again.' },
  { Icon: LifeBuoy, title: 'Help is always close', text: 'Crisis numbers for where you are sit at the bottom of every page.' },
];

const LISTEN = [
  { Icon: Headphones, title: 'Listen when you’re free', text: 'Switch on “Available” and choose the languages you speak.' },
  { Icon: Heart, title: 'People can ask for you again', text: 'Someone you helped can request you by name next time.' },
  { Icon: Clock, title: 'You decide on extra time', text: 'When someone asks for more minutes, it’s your call.' },
];

/**
 * The points beside the login and sign-up forms.
 *
 * @param {object} props
 * @param {boolean} props.asListener - True for the companion versions, false for talking.
 * @returns {import('react').ReactElement} The points.
 */
export default function AuthPoints({ asListener }) {
  return <Points items={asListener ? LISTEN : TALK} />;
}
