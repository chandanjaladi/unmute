import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowDownToLine, Banknote, Headphones, Landmark } from 'lucide-react';
import { api } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import Alert from '../components/Alert';
import SplitPage from '../components/SplitPage';
import { formatCents } from '../session/options';

const dateFormat = new Intl.DateTimeFormat(undefined, { day: 'numeric', month: 'short', hour: 'numeric', minute: '2-digit' });

/**
 * Reads a typed amount of money.
 *
 * @param {string} text - What was typed, such as "12.5" or "$12.50".
 * @returns {number | null} The amount in cents (1250), or null if it isn't an amount with at most two decimals.
 */
function toCents(text) {
  const clean = text.trim().replace(/^\$/, '');
  if (!/^\d+(\.\d{1,2})?$/.test(clean)) return null;
  return Math.round(Number(clean) * 100);
}

/**
 * The form for adding or changing the payout bank account.
 *
 * @param {object} props
 * @param {{holderName: string, bankName: string} | null} props.bank - The current account, to start the form from; null for none.
 * @param {(saved: object) => void} props.onSaved - Called with the saved account.
 * @param {(() => void) | null} props.onCancel - Called to stop editing; null hides the Cancel button.
 * @returns {import('react').ReactElement} The form.
 */
function BankForm({ bank, onSaved, onCancel }) {
  const [form, setForm] = useState({ holderName: bank?.holderName ?? '', bankName: bank?.bankName ?? '', accountNumber: '' });
  const [error, setError] = useState('');
  const [saving, setSaving] = useState(false);
  /**
   * Makes a change handler for one form field.
   *
   * @param {'holderName' | 'bankName' | 'accountNumber'} field - The field.
   * @returns {(e: import('react').ChangeEvent<HTMLInputElement>) => void} Saves that field's new value.
   */
  const update = (field) => (e) => setForm({ ...form, [field]: e.target.value });

  /**
   * Saves the bank account, or shows why it failed.
   *
   * @param {import('react').FormEvent} e - The form's submit event.
   * @returns {Promise<void>} Resolves once done.
   */
  const submit = async (e) => {
    e.preventDefault();
    setError('');
    setSaving(true);
    try {
      onSaved(await api.put('/api/listener/bank-account', form));
    } catch (err) {
      setError(err.message);
      setSaving(false);
    }
  };

  return (
    <form className="stack" onSubmit={submit} aria-label="Bank account">
      {error && <Alert tone="error">{error}</Alert>}
      <div className="field">
        <label className="field__label" htmlFor="holder">Account holder</label>
        <input id="holder" className="input" value={form.holderName} onChange={update('holderName')}
               autoComplete="name" maxLength={100} required />
      </div>
      <div className="field">
        <label className="field__label" htmlFor="bank-name">Bank</label>
        <input id="bank-name" className="input" value={form.bankName} onChange={update('bankName')}
               maxLength={100} required />
      </div>
      <div className="field">
        <label className="field__label" htmlFor="account-number">Account number or IBAN</label>
        <input id="account-number" className="input" value={form.accountNumber} onChange={update('accountNumber')}
               autoComplete="off" inputMode="text" maxLength={42} aria-describedby="account-hint" required />
        <span className="field__hint" id="account-hint">Only the last 4 characters are kept.</span>
      </div>
      <div className="btn-row btn-row--start">
        <button type="submit" className="btn btn--primary" disabled={saving}>
          {saving ? 'Saving…' : 'Save bank account'}
        </button>
        {onCancel && <button type="button" className="btn btn--quiet" onClick={onCancel}>Cancel</button>}
      </div>
    </form>
  );
}

/**
 * The transfer form: an amount (starting at the whole balance) and a button to send it to the bank.
 * Explains instead when there's no bank account or the balance is under $1.00.
 *
 * @param {object} props
 * @param {object} props.finances - The companion's finances, for the balance and bank account.
 * @param {(payout: object) => void} props.onDone - Called with the transfer once it's made.
 * @returns {import('react').ReactElement} The form or the explanation.
 */
function Transfer({ finances, onDone }) {
  const [amount, setAmount] = useState((finances.balanceCents / 100).toFixed(2));
  const [status, setStatus] = useState(null);
  const [sending, setSending] = useState(false);
  const { bank, balanceCents } = finances;

  /**
   * Checks the amount and makes the transfer, or shows why it failed.
   *
   * @param {import('react').FormEvent} e - The form's submit event.
   * @returns {Promise<void>} Resolves once done.
   */
  const submit = async (e) => {
    e.preventDefault();
    const cents = toCents(amount);
    if (cents === null) return setStatus({ tone: 'error', message: 'Enter an amount like 12.50.' });
    setStatus(null);
    setSending(true);
    try {
      onDone(await api.post('/api/listener/payouts', { amountCents: cents }));
    } catch (err) {
      setStatus({ tone: 'error', message: err.message });
    } finally {
      setSending(false);
    }
    return undefined;
  };

  if (!bank) return <p className="muted">Add a bank account to transfer your balance.</p>;
  if (balanceCents < 100) return <p className="muted">Transfers start at $1.00.</p>;

  return (
    <form className="stack" onSubmit={submit} aria-label="Transfer to bank">
      {status && <Alert tone={status.tone}>{status.message}</Alert>}
      <div className="field">
        <label className="field__label" htmlFor="amount">Amount</label>
        <div className="money-input">
          <span aria-hidden="true">$</span>
          <input id="amount" className="input" inputMode="decimal" value={amount}
                 onChange={(e) => setAmount(e.target.value)} />
        </div>
      </div>
      <button type="submit" className="btn btn--primary btn--block" disabled={sending}>
        <ArrowDownToLine size={18} aria-hidden="true" />
        {sending ? 'Sending…' : `Transfer to ${bank.bankName} ••••${bank.last4}`}
      </button>
    </form>
  );
}

/**
 * Every session's earnings and every transfer, newest first. Shows a friendly empty state when there
 * are none yet.
 *
 * @param {object} props
 * @param {object} props.finances - The companion's finances.
 * @returns {import('react').ReactElement} The list or the empty state.
 */
function Activity({ finances }) {
  const rows = [
    ...finances.earnings.map((e) => ({ key: `e${e.sessionId}`, at: e.endedAt, kind: 'earning', ...e })),
    ...finances.payouts.map((p) => ({ key: `p${p.id}`, at: p.createdAt, kind: 'payout', ...p })),
  ].sort((a, b) => Date.parse(b.at) - Date.parse(a.at));

  if (!rows.length) {
    return (
      <div className="card empty">
        <span className="empty__icon"><Headphones size={30} aria-hidden="true" /></span>
        <h2 className="title-md">Nothing here yet</h2>
        <p>What you earn from each session shows up here.</p>
        <Link to="/listen" className="btn btn--primary empty__action">Go to Listen</Link>
      </div>
    );
  }

  return (
    <ul className="ledger">
      {rows.map((row) => (
        <li key={row.key} className="ledger__row">
          <span className={`ledger__icon ledger__icon--${row.kind}`} aria-hidden="true">
            {row.kind === 'earning' ? <Headphones size={18} /> : <Landmark size={18} />}
          </span>
          <span className="ledger__what">
            <strong>
              {row.kind === 'earning' ? `Listened to ${row.displayName || 'Anonymous'}` : `To ${row.bankName} ••••${row.last4}`}
            </strong>
            <span>
              {dateFormat.format(new Date(row.at))}
              {row.kind === 'earning' && ` · ${row.language} · ${row.minutesListened} min`}
              {row.kind === 'earning' && row.coveredByUnmute && ' · paid by Unmute'}
            </span>
          </span>
          <span className={`ledger__amount ledger__amount--${row.kind}`}>
            {row.kind === 'earning' ? '+' : '−'}{formatCents(row.kind === 'earning' ? row.earningsCents : row.amountCents)}
          </span>
        </li>
      ))}
    </ul>
  );
}

/**
 * A companion's money: balance, transfers to their bank, the bank account, and every session and
 * transfer. Accounts for talking get a note instead.
 *
 * @returns {import('react').ReactElement} The earnings page.
 */
function Earnings() {
  const { user } = useAuth();
  const [finances, setFinances] = useState(null);
  const [error, setError] = useState('');
  const [editingBank, setEditingBank] = useState(false);
  const [notice, setNotice] = useState('');
  const [version, setVersion] = useState(0);
  /**
   * Loads the finances again, after a change.
   */
  const reload = () => setVersion((v) => v + 1);

  useEffect(() => {
    if (user.role !== 'listener') return undefined;
    let cancelled = false;
    api.get('/api/listener/finances')
      .then((data) => !cancelled && setFinances(data))
      .catch((err) => !cancelled && setError(err.message));
    return () => {
      cancelled = true;
    };
  }, [user.role, version]);

  if (user.role !== 'listener') {
    return (
      <div className="card empty">
        <span className="empty__icon"><Banknote size={30} aria-hidden="true" /></span>
        <h1 className="title-md">Earnings are for companions</h1>
        <p>Companions are paid for the time they spend listening.</p>
        <Link to="/listener-signup" className="btn btn--primary empty__action">Become a companion</Link>
      </div>
    );
  }
  if (error) return <Alert tone="error">{error}</Alert>;
  if (!finances) return <p className="muted center" role="status">Loading your earnings…</p>;

  const showBankForm = !finances.bank || editingBank;

  return (
    <SplitPage
      variant="earnings"
      aside={
        <>
          <header className="page-head page-head--start">
            <span className="eyebrow">Companion</span>
            <h1>Earnings</h1>
            <p>You keep {finances.companionPercent}% of the time price of every session you listen to.</p>
          </header>
          <section className="card stack balance" aria-label="Balance">
            <div>
              <span className="balance__label">Available to transfer</span>
              <strong className="balance__amount">{formatCents(finances.balanceCents)}</strong>
            </div>
            <dl className="balance__totals">
              <div><dt>Earned</dt><dd>{formatCents(finances.totalEarnedCents)}</dd></div>
              <div><dt>Transferred</dt><dd>{formatCents(finances.paidOutCents)}</dd></div>
            </dl>
            <p className="muted">
              {finances.ratingCount
                ? `People rated their sessions with you ${finances.averageRating.toFixed(1)} out of 5 (${finances.ratingCount} ${finances.ratingCount === 1 ? 'rating' : 'ratings'}).`
                : 'No ratings yet. People can say how a session felt when it ends.'}
            </p>
            {notice && <Alert tone="success">{notice}</Alert>}
            {/* Remounts when the balance changes, so the amount starts at the new balance. */}
            <Transfer key={finances.balanceCents} finances={finances}
                      onDone={(payout) => {
                        setNotice(`${formatCents(payout.amountCents)} is on its way to ${payout.bankName} ••••${payout.last4}.`);
                        reload();
                      }} />
          </section>
        </>
      }
    >
      <section className="card stack" aria-labelledby="bank-heading">
        <h2 className="card__title" id="bank-heading">Bank account</h2>
        {showBankForm ? (
          <BankForm bank={finances.bank} onCancel={finances.bank ? () => setEditingBank(false) : null}
                    onSaved={() => {
                      setEditingBank(false);
                      reload();
                    }} />
        ) : (
          <div className="bank">
            <span className="ledger__icon ledger__icon--payout" aria-hidden="true"><Landmark size={18} /></span>
            <span className="ledger__what">
              <strong>{finances.bank.bankName} ••••{finances.bank.last4}</strong>
              <span>{finances.bank.holderName}</span>
            </span>
            <button type="button" className="btn btn--quiet btn--sm" onClick={() => setEditingBank(true)}>Change</button>
          </div>
        )}
        <p className="muted">Transfers are a demo for now: they're recorded, but no money moves yet.</p>
      </section>

      <section aria-labelledby="activity-heading" className="activity">
        <h2 className="section-title" id="activity-heading">Activity</h2>
        <Activity finances={finances} />
      </section>
    </SplitPage>
  );
}

export default Earnings;
