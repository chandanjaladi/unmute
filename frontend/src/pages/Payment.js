import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useSession } from '../session/SessionContext';
import { BASE_PRICE, SERVICE_FEE, formatPrice } from '../session/options';

const METHODS = [
  { id: 'card', label: 'Card', icon: 'fa-brands fa-cc-visa' },
  { id: 'paypal', label: 'PayPal', icon: 'fa-brands fa-paypal' },
  { id: 'wallet', label: 'Wallet', icon: 'fa-solid fa-wallet' },
];

// Demo checkout: no money moves. It shows what the speaker picked and continues the flow.
function Payment() {
  const { session, markPaid } = useSession();
  const navigate = useNavigate();
  const [method, setMethod] = useState('card');

  const handleCheckout = () => {
    markPaid();
    navigate('/speaker-entry');
  };

  return (
    <div className="card wide">
      <h1 className="page-title">payment</h1>

      <div className="payment-options" role="radiogroup" aria-label="Payment method">
        {METHODS.map((m) => (
          <button key={m.id} type="button" role="radio" aria-checked={method === m.id}
                  className={`payment-option${method === m.id ? ' selected' : ''}`}
                  onClick={() => setMethod(m.id)}>
            <i className={m.icon} aria-hidden="true" />
            <span>{m.label}</span>
          </button>
        ))}
      </div>

      <div className="details">
        <h3>session details</h3>
        <div className="detail-row"><span>Language</span><span>{session.language}</span></div>
        <div className="detail-row"><span>Duration</span><span>{session.duration} mins</span></div>
        <div className="detail-row"><span>Base price</span><span>{formatPrice(BASE_PRICE)}</span></div>
        <div className="detail-row"><span>Service fee</span><span>{formatPrice(SERVICE_FEE)}</span></div>
        <div className="detail-row total"><span>Total</span><span>{formatPrice(BASE_PRICE + SERVICE_FEE)}</span></div>
      </div>

      <button type="button" className="full" onClick={handleCheckout}>proceed to checkout</button>
      <p className="muted">This is a demo. No payment is taken; checkout goes straight to your session.</p>
    </div>
  );
}

export default Payment;
