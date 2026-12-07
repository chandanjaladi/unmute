import { Link } from 'react-router-dom';
import { HeartHandshake, ShieldCheck, Users } from 'lucide-react';
import SplitPage, { Points } from '../components/SplitPage';
import { CONTACT_EMAIL, LEGAL_UPDATED } from '../legal/contact';
import { FREE_PERCENT } from '../session/options';

/**
 * The Terms of service, in plain language. A starting point: have a lawyer review it before launch.
 *
 * @returns {import('react').ReactElement} The terms page.
 */
function Terms() {
  return (
    <SplitPage
      variant="legal"
      aside={
        <>
          <header className="page-head page-head--start">
            <h1>Terms of service</h1>
            <p>Last updated {LEGAL_UPDATED}.</p>
          </header>
          <Points items={[
            { Icon: HeartHandshake, title: 'Not an emergency service', text: 'If you are in danger, call your local emergency number.' },
            { Icon: Users, title: 'Peers, not professionals', text: 'Companions listen; they are not therapists or doctors.' },
            { Icon: ShieldCheck, title: 'Be kind', text: 'Harassment, scams and sharing contact details get accounts suspended.' },
          ]} />
        </>
      }
    >
      <article className="card legal">
        <section>
          <h2>1. What Unmute is</h2>
          <p>
            Unmute connects people who want to talk (talkers) with people who want to listen (companions) for
            voice sessions. Companions are members of the public who have agreed to our companion pledge. They are
            not therapists, counsellors, doctors or emergency responders, and nothing on Unmute is medical or
            professional advice.
          </p>
        </section>
        <section>
          <h2>2. Not for emergencies</h2>
          <p>
            Unmute is not a crisis or emergency service. If you or someone else is in danger, call your local
            emergency number now. The <Link to="/help">Help page</Link> lists emergency and support numbers by
            country.
          </p>
        </section>
        <section>
          <h2>3. Who can use Unmute</h2>
          <p>
            You must be 18 or older, or the age of majority where you live if that is higher. You may talk with an
            account or as a guest. Companions need an account, must take the pledge, and are reviewed before they
            can take sessions.
          </p>
        </section>
        <section>
          <h2>4. How to treat each other</h2>
          <ul>
            <li>Be respectful. No harassment, threats, hate or sexual content.</li>
            <li>Keep it on Unmute. Don't ask for or share phone numbers, social media, addresses or money.</li>
            <li>Don't record sessions or share what someone told you.</li>
            <li>Companions: listen, don't judge, and don't give medical, legal or financial advice.</li>
          </ul>
          <p>
            You can report or block anyone you had a session with. We review reports and may suspend accounts that
            break these rules, without notice. If you think a suspension is a mistake, write to us at{' '}
            <a href={`mailto:${CONTACT_EMAIL}`}>{CONTACT_EMAIL}</a>.
          </p>
        </section>
        <section>
          <h2>5. Sessions and payment</h2>
          <p>
            Prices are shown before you confirm. If you talk for less than {FREE_PERCENT}% of the time you booked,
            you are not charged. Cancelling before a companion joins is free. If your companion ends a session early,
            you pay only for the minutes you talked. Extra time is added only if your companion agrees, and only then
            is it charged. While Unmute is in its early version, checkout is a demonstration and no money is taken.
          </p>
        </section>
        <section>
          <h2>6. Companions' earnings</h2>
          <p>
            Companions earn a share of the time price of their sessions, shown before they accept. While Unmute is in
            its early version, transfers to a bank are recorded but no money is moved.
          </p>
        </section>
        <section>
          <h2>7. Our responsibility</h2>
          <p>
            We work to keep Unmute safe and running, but we can't promise it will always be available, or control
            what people say in sessions. To the extent the law allows, we are not responsible for what companions or
            talkers say or do, or for losses that come from using Unmute. Nothing here limits rights you have by law.
          </p>
        </section>
        <section>
          <h2>8. Changes</h2>
          <p>
            We may update these terms. If the change is important, we'll tell you in the app before it applies.
            Questions: <a href={`mailto:${CONTACT_EMAIL}`}>{CONTACT_EMAIL}</a>. See also our{' '}
            <Link to="/privacy">Privacy policy</Link>.
          </p>
        </section>
      </article>
    </SplitPage>
  );
}

export default Terms;
