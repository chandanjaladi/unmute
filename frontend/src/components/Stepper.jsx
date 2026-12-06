import { Check } from 'lucide-react';

const STEPS = ['Choose', 'Confirm', 'Join'];

// Where you are in starting a session: Choose -> Confirm -> Join.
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
