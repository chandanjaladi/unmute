import { findHelpline, inCountry, telHref } from '../help/helplines';
import { useCountry } from '../locale/country';

/**
 * A phone number that dials when tapped.
 *
 * @param {object} props
 * @param {string} props.number - The number as written.
 * @returns {import('react').ReactElement} The link.
 */
const Tel = ({ number }) => <a href={telHref(number)}>{number}</a>;

/**
 * A country's emergency numbers as call links, written as a list: "999 or 112", "112, 144 or 15".
 *
 * @param {object} props
 * @param {import('../help/helplines').Helpline['emergency']} props.emergency - The numbers.
 * @returns {import('react').ReactElement[]} The links with separators.
 */
function EmergencyNumbers({ emergency }) {
  return emergency.map(({ number }, i) => (
    <span key={number}>
      {i > 0 && (i === emergency.length - 1 ? ' or ' : ', ')}
      <Tel number={number} />
    </span>
  ));
}

/**
 * The emergency and support numbers for where the person is.
 *
 * @returns {import('../help/helplines').Helpline | null} Their country's entry, or null if there's no
 *   telling where they are or no numbers for it.
 */
export function useHelpline() {
  return findHelpline(useCountry());
}

/**
 * The one-line crisis note in the footer, for wherever the person is.
 *
 * @returns {import('react').ReactElement} "In crisis? Call ..." with their numbers, or a generic line.
 */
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

/**
 * The fuller crisis text on the Help page, for wherever the person is.
 *
 * @returns {import('react').ReactElement} A paragraph naming their country's emergency and support numbers,
 *   or a generic one if there's no telling where they are.
 */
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
