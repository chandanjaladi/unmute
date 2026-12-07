import { formatClock } from '../session/options';

const RADIUS = 90;
const CIRCUMFERENCE = 2 * Math.PI * RADIUS;

// The session ring. With `secondsLeft` it empties as time passes; without it, it's the calm
// breathing ring shown while waiting, with whatever is passed as children in the middle.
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

/** Seconds left in a live session, by the server's clock. */
export function secondsLeft(view, serverNowMs) {
  const end = Date.parse(view.connectedAt) + view.minutes * 60_000;
  // The 1-second tick can lag the start by a moment; never show more than the session's length.
  return Math.min(view.minutes * 60, Math.max(0, Math.ceil((end - serverNowMs) / 1000)));
}

/** Whole seconds since the clock started. */
export function secondsTalked(view, untilMs) {
  return Math.max(0, Math.floor((untilMs - Date.parse(view.connectedAt)) / 1000));
}
