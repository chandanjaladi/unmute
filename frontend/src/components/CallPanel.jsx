import { Mic, MicOff } from 'lucide-react';
import { useCall } from '../calls/useCall';
import Alert from './Alert';

/** What each call status says, given the other person's name. */
const STATUS = {
  /**
   * Setting up.
   *
   * @returns {string} The status line.
   */
  connecting: () => 'Connecting your call…',
  /**
   * The other person's screen isn't open yet.
   *
   * @param {string} name - The other person.
   * @returns {string} The status line.
   */
  waiting: (name) => `Waiting for ${name} to open their screen…`,
  /**
   * Talking.
   *
   * @param {string} name - The other person.
   * @returns {string} The status line.
   */
  connected: (name) => `You're connected with ${name}`,
  /**
   * The connection dropped and is being restored.
   *
   * @returns {string} The status line.
   */
  reconnecting: () => 'Reconnecting…',
};

/**
 * The voice call during a session: its status, the microphone, a mute button, and the other person's
 * audio. Hanging up is the session's End button.
 *
 * @param {object} props
 * @param {number} props.sessionId - The running session.
 * @param {string} props.name - The other person, as shown in the status ("Lena", "Anonymous").
 * @returns {import('react').ReactElement} The call panel.
 */
export default function CallPanel({ sessionId, name }) {
  const { status, micProblem, muted, otherMuted, toggleMute, audioRef } = useCall(sessionId);

  if (status === 'unsupported') {
    return (
      <div className="session-note">
        <Alert>Voice calls don't work in this browser. Try a recent Chrome, Edge, Firefox or Safari.</Alert>
      </div>
    );
  }

  return (
    <section className="call" aria-label="Voice call">
      <p className={`call__status call__status--${status}`} role="status">
        <span className="call__dot" aria-hidden="true" />
        {(STATUS[status] ?? STATUS.connecting)(name)}
      </p>
      {otherMuted && status === 'connected' && <p className="muted">{name} muted their microphone.</p>}
      {micProblem && (
        <Alert tone="error">
          {micProblem === 'blocked'
            ? 'Your microphone is blocked. Allow it from the icon in your browser’s address bar, then reload this page.'
            : 'No microphone was found. You can still hear the other person.'}
        </Alert>
      )}
      {!micProblem && (
        <button type="button" className={`btn btn--secondary call__mute${muted ? ' is-muted' : ''}`}
                aria-pressed={muted} onClick={toggleMute}>
          {muted ? <MicOff size={18} aria-hidden="true" /> : <Mic size={18} aria-hidden="true" />}
          {muted ? 'Unmute' : 'Mute'}
        </button>
      )}
      {/* The other person's voice. */}
      <audio ref={audioRef} autoPlay />
    </section>
  );
}
