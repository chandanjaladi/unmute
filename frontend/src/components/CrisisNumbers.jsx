import { findHelpline, inCountry, telHref } from '../help/helplines';
import { useCountry } from '../locale/country';

const Tel = ({ number }) => <a href={telHref(number)}>{number}</a>;

/** "112 or 911" style list of a country's emergency numbers, as call links. */
function EmergencyNumbers({ emergency }) {
  return emergency.map(({ number }, i) => (
    <span key={number}>
      {i > 0 && (i === emergency.length - 1 ? ' or ' : ', ')}
      <Tel number={number} />
    </span>
  ));
}

/** The person's country's helpline entry, or null if we can't tell or have no numbers for it. */
export function useHelpline() {
  return findHelpline(useCountry());
}

/** The one-line crisis note in the footer, for wherever the person is. */
export function CrisisLine() {
  const helpline = useHelpline();
  if (!helpline) return <span>In crisis? Call your local emergency number.</span>;
  const support = helpline.support[0];
  return (
    <span>
      In crisis? Call <EmergencyNumbers emergency={helpline.emergency} />
      {support && (
        <>
          {' '}or {support.name} <Tel number={support.number} />
        </>
      )}
    </span>
  );
}

/** The fuller crisis text on the Help page. */
export function CrisisDetails() {
  const helpline = useHelpline();
  if (!helpline) {
    return (
      <p>
        Unmute isn't an emergency service. If you're in danger, call your local emergency number now. Find the
        right number and a free support line for where you are below.
      </p>
    );
  }
  return (
    <p>
      Unmute isn't an emergency service. If you're in danger {inCountry(helpline.country)}, call{' '}
      <EmergencyNumbers emergency={helpline.emergency} />.
      {helpline.support.map(({ name, number }) => (
        <span key={name}>
          {' '}You can also call {name}, free, on <Tel number={number} />.
        </span>
      ))}
    </p>
  );
}
