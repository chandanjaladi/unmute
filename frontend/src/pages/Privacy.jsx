import { Link } from 'react-router-dom';
import { EyeOff, Lock, MicOff } from 'lucide-react';
import SplitPage, { Points } from '../components/SplitPage';
import { CONTACT_EMAIL, LEGAL_UPDATED } from '../legal/contact';

/**
 * The Privacy policy, in plain language, matching what the app actually stores. A starting point:
 * have a lawyer review it before launch.
 *
 * @returns {import('react').ReactElement} The privacy page.
 */
function Privacy() {
  return (
    <SplitPage
      variant="legal"
      aside={
        <>
          <header className="page-head page-head--start">
            <h1>Privacy policy</h1>
            <p>Last updated {LEGAL_UPDATED}.</p>
          </header>
          <Points items={[
            { Icon: MicOff, title: 'Calls are never recorded', text: 'Voice goes straight between your two browsers.' },
            { Icon: EyeOff, title: 'Anonymous to your companion', text: 'They see only the name you choose, or "Anonymous".' },
            { Icon: Lock, title: 'We never sell your data', text: 'It is used only to run Unmute.' },
          ]} />
        </>
      }
    >
      <article className="card legal">
        <section>
          <h2>What we keep</h2>
          <ul>
            <li><strong>Your account:</strong> name, email, username and a scrambled (hashed) version of your password.
              Guests have none of these.</li>
            <li><strong>Your sessions:</strong> language, length, times, the name you chose to share, what it cost, and
              for companions what they earned.</li>
            <li><strong>Feedback and safety:</strong> ratings and comments you give, reports you make or that are made
              about you, and people you block.</li>
            <li><strong>Companions:</strong> the languages you listen in, your pledge, your bank's name, the account
              holder's name and the last four characters of your account number. We never store the full number.</li>
            <li><strong>Alerts:</strong> if you turn on alerts, the address your browser's push service gives us.</li>
          </ul>
        </section>
        <section>
          <h2>What we never keep</h2>
          <p>
            We never record or store the audio of a call. Calls connect your browser directly to the other person's,
            and our server only helps the two browsers find each other.
          </p>
        </section>
        <section>
          <h2>Who sees what</h2>
          <p>
            Your companion sees only the name you choose for a session, or "Anonymous". Talkers see only their
            companion's first name. Our admins see reports and the accounts involved, to keep people safe. We don't
            sell your information or use it for advertising.
          </p>
        </section>
        <section>
          <h2>Services we use</h2>
          <p>
            To send email (such as password resets), to deliver alerts through your browser's push service, and to help
            browsers connect for calls, we pass the minimum needed to those services. In the early version, payments are
            a demonstration and no card details are collected.
          </p>
        </section>
        <section>
          <h2>Cookies and your device</h2>
          <p>
            We use a cookie to keep you logged in and one to protect forms from forgery. On your device we remember your
            last language and, if you choose one, your country, so crisis numbers fit where you are. Nothing is used to
            track you across other sites.
          </p>
        </section>
        <section>
          <h2>Your choices</h2>
          <p>
            You can change your name, email and password on your Account page, turn alerts on or off, and unblock
            people. To get a copy of your information or have your account deleted, write to{' '}
            <a href={`mailto:${CONTACT_EMAIL}`}>{CONTACT_EMAIL}</a>.
          </p>
        </section>
        <section>
          <h2>Changes</h2>
          <p>
            If we change this policy in an important way, we'll tell you in the app before it applies. See also our{' '}
            <Link to="/terms">Terms of service</Link>.
          </p>
        </section>
      </article>
    </SplitPage>
  );
}

export default Privacy;
