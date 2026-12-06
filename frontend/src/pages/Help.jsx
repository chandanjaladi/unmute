import { Link } from 'react-router-dom';

function Help() {
  return (
    <div className="card wide prose">
      <h1 className="page-title">Help</h1>

      <section className="crisis" aria-labelledby="crisis-heading">
        <h2 id="crisis-heading">If you need help right now</h2>
        <p>
          Unmute is a place to be heard. It is not an emergency or medical service. If you are in danger or
          thinking about harming yourself, call <strong>112</strong> (emergency services in India) or the
          free Tele-MANAS mental health helpline on <strong>14416</strong>. Outside India, call your local
          emergency number.
        </p>
      </section>

      <h2>What is Unmute?</h2>
      <p>
        A private way to talk to someone who will listen: no identities, no judgments. You choose a language
        and how long you want to talk, and a listener joins you for an audio call.
      </p>

      <h2>How a session works</h2>
      <ol>
        <li>On the <Link to="/">home page</Link>, pick a language and a duration, then press <em>Unmute</em>.</li>
        <li>Review the session details and check out.</li>
        <li>Enter a name if you like, or leave it blank to stay anonymous.</li>
        <li>Talk. The session ends on its own when the time is up, or you can end it early.</li>
      </ol>
      <p className="muted left">
        Audio calling and real payments are still being built. Today the session screen runs the timer and
        checkout is a demo that takes no money.
      </p>

      <h2>Do I need an account?</h2>
      <p>
        No, you can start a session without one. An account lets you keep settings and, once sessions are
        recorded, see your <Link to="/history">history</Link>.{' '}
        <Link to="/signup">Sign up</Link> or <Link to="/login">log in</Link>.
      </p>

      <h2>Becoming a listener</h2>
      <p>
        Listeners volunteer to hear people out. Create a listener account on the{' '}
        <Link to="/listener-signup">listener sign-up page</Link>, then log in through{' '}
        <Link to="/listener-login">listener login</Link>.
      </p>

      <h2>Privacy</h2>
      <p>
        A session only shows the listener the name you choose to give, if any. Your password is stored
        encrypted (hashed) and is never shown to anyone.
      </p>
    </div>
  );
}

export default Help;
