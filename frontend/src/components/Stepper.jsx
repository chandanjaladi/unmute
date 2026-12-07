import { Check } from 'lucide-react';

const STEPS = ['Choose', 'Confirm', 'Join'];

/**
 * Where you are in starting a session: Choose, Confirm, Join.
 *
 * @param {object} props
 * @param {1 | 2 | 3} props.current - The step you're on.
 * @returns {import('react').ReactElement} The step indicator.
 */
export default function Stepper({ current }) {
  return (
    <ol className="stepper" aria-label={`Step ${current} of ${STEPS.length}`}>
      {STEPS.map((label, i) => {
        const step = i + 1;
        const state = step < current ? 'done' : step === current ? 'current' : 'todo';
        return (
          <li key={label} className={`stepper__step stepper__step--${state}`}
              aria-current={state === 'current' ? 'step' : undefined}>
            <span className="stepper__dot">{state === 'done' ? <Check size={14} aria-hidden="true" /> : step}</span>
            <span className="stepper__label">{label}</span>
          </li>
        );
      })}
    </ol>
  );
}
