import { formatClock } from '../session/options';

const RADIUS = 90;
const CIRCUMFERENCE = 2 * Math.PI * RADIUS;

/**
 * The session ring. With `secondsLeft` it empties as time passes and shows the time; without it,
 * it's the calm breathing ring shown while waiting, with `children` in the middle.
 *
 * @param {object} props
 * @param {number} [props.secondsLeft] - Seconds remaining; leave out for the waiting ring.
 * @param {number} [props.total] - The session's full length in seconds, to size the progress.
 * @param {string} [props.label] - Small text under the time, such as "remaining".
 * @param {import('react').ReactNode} [props.children] - What to show in the middle of the waiting ring.
 * @returns {import('react').ReactElement} The ring.
 */
export default function Ring({ secondsLeft, total, label, children }) {
  const timed = secondsLeft !== undefined;
  const live = timed ? secondsLeft > 0 : true;
  return (
    <div className={`ring${live ? ' ring--live' : ''}${timed ? '' : ' ring--waiting'}`}>
      <svg viewBox="0 0 200 200" aria-hidden="true">
        <circle className="ring__track" cx="100" cy="100" r={RADIUS} />
        {timed && (
          <circle className="ring__progress" cx="100" cy="100" r={RADIUS}
                  strokeDasharray={CIRCUMFERENCE}
                  strokeDashoffset={CIRCUMFERENCE * (1 - secondsLeft / total)} />
        )}
      </svg>
      <div className="ring__center">
        {timed ? (
          <>
            <span className="ring__time" role="timer" aria-live="off">{formatClock(secondsLeft)}</span>
            <span className="ring__label">{label}</span>
          </>
        ) : (
          children
        )}
      </div>
    </div>
  );
}

/**
 * Seconds left in a live session, by the server's clock. Never more than the session's length,
 * since the once-a-second tick can lag the start by a moment.
 *
 * @param {import('../session/live').SessionView} view - The live session.
 * @param {number} serverNowMs - The server's current time in milliseconds.
 * @returns {number} Whole seconds left; 0 once time is up.
 */
export function secondsLeft(view, serverNowMs) {
  const end = Date.parse(view.connectedAt) + view.minutes * 60_000;
  // The 1-second tick can lag the start by a moment; never show more than the session's length.
  return Math.min(view.minutes * 60, Math.max(0, Math.ceil((end - serverNowMs) / 1000)));
}

/**
 * Whole seconds since the clock started.
 *
 * @param {import('../session/live').SessionView} view - The session; must have connectedAt.
 * @param {number} untilMs - The end point in milliseconds: now, or when it ended.
 * @returns {number} Whole seconds; never negative.
 */
export function secondsTalked(view, untilMs) {
  return Math.max(0, Math.floor((untilMs - Date.parse(view.connectedAt)) / 1000));
}
