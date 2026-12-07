import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { ArrowLeft, CircleDollarSign, Clock, CreditCard, HeartHandshake, ShieldCheck, Wallet } from 'lucide-react';
import SplitPage, { Points } from '../components/SplitPage';
import Stepper from '../components/Stepper';
import { useSession } from '../session/SessionContext';
import { FREE_PERCENT, formatPrice, formatSpan, freeSeconds, sessionPrice } from '../session/options';

const METHODS = [
  { id: 'card', label: 'Card', Icon: CreditCard },
  { id: 'paypal', label: 'PayPal', Icon: CircleDollarSign },
  { id: 'wallet', label: 'Wallet', Icon: Wallet },
];

/**
 * Step 2, Confirm: what was picked, the price, how to pay, and the free-if-it-isn't-right rule.
 * A demo checkout: no money moves.
 *
 * @returns {import('react').ReactElement} The confirm page.
 */
function Payment() {
  const { session, markPaid } = useSession();
  const navigate = useNavigate();
  const [method, setMethod] = useState('card');

  /**
   * Records that the booking was confirmed and goes on to Join.
   */
  const handleConfirm = () => {
    markPaid();
    navigate('/speaker-entry');
  };

  const free = `${formatSpan(freeSeconds(session.duration))} of ${session.duration} min`;
  const aside = (
    <>
      <Link to="/" className="back-link"><ArrowLeft size={16} aria-hidden="true" /> Change</Link>
      <Stepper current={2} />
      <header className="page-head page-head--start">
        <h1>Confirm your session</h1>
        <p>Check the details, then you're one step from talking.</p>
      </header>
      <Points items={[
        { Icon: HeartHandshake, title: 'Free if it isn’t right', text: `Talk for less than ${FREE_PERCENT}% of your time (${free}) and pay nothing.` },
        { Icon: Clock, title: 'More time, if you both want it', text: 'Ask during the session. You’re only charged if your companion says yes.' },
        { Icon: ShieldCheck, title: 'Nothing is taken today', text: 'This is a demo checkout. No payment is taken.' },
      ]} />
    </>
  );

  return (
    <SplitPage aside={aside}>
      <div className="card stack">
        <div className="summary">
          <div className="summary__row"><span>Language</span><strong>{session.language}</strong></div>
          <div className="summary__row"><span>Duration</span><strong>{session.duration} min</strong></div>
          {session.companion && (
            <div className="summary__row"><span>Companion</span><strong>{session.companion.name}</strong></div>
          )}
          <div className="summary__row summary__row--total">
            <span>Total</span><strong>{formatPrice(sessionPrice(session.duration))}</strong>
          </div>
        </div>

        <div className="field">
          <span className="field__label" id="method-label">Pay with</span>
          <div className="methods" role="radiogroup" aria-labelledby="method-label">
            {METHODS.map(({ id, label, Icon }) => (
              <button key={id} type="button" role="radio" aria-checked={method === id} className="method"
                      onClick={() => setMethod(id)}>
                <Icon size={22} aria-hidden="true" />
                {label}
              </button>
            ))}
          </div>
        </div>

        <p className="reassure mobile-only">
          <HeartHandshake size={18} aria-hidden="true" />
          Not the right fit? If you talk for less than {FREE_PERCENT}% of your time ({free}), you won't be
          charged.
        </p>

        <button type="button" className="btn btn--primary btn--lg btn--block" onClick={handleConfirm}>
          Confirm
        </button>
        <p className="muted center mobile-only">Demo checkout. No payment is taken.</p>
      </div>
    </SplitPage>
  );
}

export default Payment;
