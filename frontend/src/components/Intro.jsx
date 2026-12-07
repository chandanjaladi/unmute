import { useEffect, useRef, useState } from 'react';

// "From silence to being heard."
// A thin, muted line (silence) draws out from the centre, then slowly swells into a
// living voice wave that warms from grey to clay. Two softer echoes join it: someone
// listening. The name rises beneath, then the whole thing lifts away into the app.
// Plays on every full page load; a click, tap or key press skips it.

const W = 560;
const H = 160;
const MID = H / 2;
const SAMPLES = 140;
const MAX_AMPLITUDE = 50;

// Timeline, in milliseconds.
const DRAW_END = 700;
const VOICE_END = 2000;
const WORD_AT = 1500;
const TAGLINE_AT = 1900;
const LEAVE_AT = 3200;
const LEAVE_MS = 600;

const SILENT = [138, 127, 112]; // --ink-muted
const VOICE = [181, 104, 63]; // --clay

/**
 * Keeps a number between 0 and 1.
 *
 * @param {number} v - Any number.
 * @returns {number} v, limited to 0..1.
 */
const clamp01 = (v) => Math.min(1, Math.max(0, v));
/**
 * Cubic ease-in-out: starts and ends gently.
 *
 * @param {number} t - Progress from 0 to 1.
 * @returns {number} Eased progress from 0 to 1.
 */
const easeInOut = (t) => (t < 0.5 ? 4 * t * t * t : 1 - (-2 * t + 2) ** 3 / 2);
/**
 * Cubic ease-out: starts quickly, settles gently.
 *
 * @param {number} t - Progress from 0 to 1.
 * @returns {number} Eased progress from 0 to 1.
 */
const easeOut = (t) => 1 - (1 - t) ** 3;
/**
 * Blends two RGB colours.
 *
 * @param {number[]} a - The starting colour, [r, g, b].
 * @param {number[]} b - The ending colour, [r, g, b].
 * @param {number} t - How far to blend, 0 (all a) to 1 (all b).
 * @returns {number[]} The blended colour, [r, g, b], rounded.
 */
const mix = (a, b, t) => a.map((v, i) => Math.round(v + (b[i] - v) * t));

/**
 * One voice line as an SVG path: quiet at the edges (an envelope), richer in the middle (three
 * harmonics).
 *
 * @param {number} drawn - How much of the line is drawn out from the centre, 0 to 1.
 * @param {number} amplitude - How loud the voice is, 0 (a flat line: silence) to 1.
 * @param {number} phase - Moves the wave along, so it lives.
 * @returns {string} The path's `d` attribute.
 */
function wavePath(drawn, amplitude, phase) {
  const half = (W / 2) * drawn;
  const x0 = W / 2 - half;
  const span = half * 2;
  let d = '';
  for (let i = 0; i <= SAMPLES; i++) {
    const x = x0 + (span * i) / SAMPLES;
    const u = x / W;
    const envelope = Math.sin(Math.PI * u) ** 1.6;
    const voice =
      0.62 * Math.sin(2 * Math.PI * 1.5 * u + phase) +
      0.28 * Math.sin(2 * Math.PI * 3.2 * u - 1.4 * phase) +
      0.1 * Math.sin(2 * Math.PI * 6 * u + 0.8 * phase);
    const y = MID - MAX_AMPLITUDE * amplitude * envelope * voice;
    d += `${i ? 'L' : 'M'}${x.toFixed(1)} ${y.toFixed(1)}`;
  }
  return d;
}

/**
 * Whether the person asked their device for less motion.
 *
 * @returns {boolean} True if they did; the intro then shows its last frame and leaves sooner.
 */
function prefersReducedMotion() {
  return window.matchMedia?.('(prefers-reduced-motion: reduce)').matches ?? false;
}

/**
 * The opening animation, "From silence to being heard": a thin muted line (silence) draws out from
 * the centre, then swells into a living voice wave that warms from grey to clay. Two softer echoes join
 * it: someone listening. The name rises beneath, then it all lifts away into the app. Plays on every full
 * page load; a click, tap or key press skips it.
 *
 * @param {object} props
 * @param {() => void} props.onDone - Called once the intro has finished leaving.
 * @returns {import('react').ReactElement} The full-screen intro.
 */
export default function Intro({ onDone }) {
  const voiceRef = useRef(null);
  const echo1Ref = useRef(null);
  const echo2Ref = useRef(null);
  const [showWord, setShowWord] = useState(false);
  const [showTagline, setShowTagline] = useState(false);
  const [leaving, setLeaving] = useState(false);

  useEffect(() => {
    const reduced = prefersReducedMotion();
    const start = performance.now();
    let frame;
    let finished = false;
    const timers = [];

    /**
     * Draws one frame of the waves.
     *
     * @param {number} elapsed - Milliseconds since the intro started.
     */
    const draw = (elapsed) => {
      const drawn = reduced ? 1 : easeOut(clamp01(elapsed / DRAW_END));
      const voice = reduced ? 1 : easeInOut(clamp01((elapsed - DRAW_END) / (VOICE_END - DRAW_END)));
      const phase = elapsed * 0.0022;

      voiceRef.current?.setAttribute('d', wavePath(drawn, voice, phase));
      voiceRef.current?.setAttribute('stroke', `rgb(${mix(SILENT, VOICE, voice).join(',')})`);
      echo1Ref.current?.setAttribute('d', wavePath(drawn, voice * 0.62, phase + 1.3));
      echo1Ref.current?.setAttribute('opacity', (voice * 0.55).toFixed(3));
      echo2Ref.current?.setAttribute('d', wavePath(drawn, voice * 0.38, phase + 2.6));
      echo2Ref.current?.setAttribute('opacity', (voice * 0.45).toFixed(3));
    };

    /**
     * The animation loop: draws a frame, then asks for the next.
     *
     * @param {number} now - The frame's timestamp from requestAnimationFrame.
     */
    const tick = (now) => {
      draw(now - start);
      if (!finished) frame = requestAnimationFrame(tick);
    };

    /**
     * Shows the name and tagline, starts lifting away, and calls onDone once that's finished. Does
     * nothing if already leaving.
     */
    const leave = () => {
      if (finished) return;
      setShowWord(true);
      setShowTagline(true);
      setLeaving(true);
      timers.push(setTimeout(() => {
        finished = true;
        cancelAnimationFrame(frame);
        onDone();
      }, LEAVE_MS));
    };

    frame = requestAnimationFrame(tick);
    timers.push(setTimeout(() => setShowWord(true), reduced ? 0 : WORD_AT));
    timers.push(setTimeout(() => setShowTagline(true), reduced ? 0 : TAGLINE_AT));
    timers.push(setTimeout(leave, reduced ? 1400 : LEAVE_AT));

    /**
     * Skips straight to the app on any key, click or tap.
     */
    const skip = () => leave();
    window.addEventListener('keydown', skip);
    window.addEventListener('pointerdown', skip);

    return () => {
      finished = true;
      cancelAnimationFrame(frame);
      timers.forEach(clearTimeout);
      window.removeEventListener('keydown', skip);
      window.removeEventListener('pointerdown', skip);
    };
  }, [onDone]);

  return (
    <div className={`intro${leaving ? ' intro--leaving' : ''}`} aria-hidden="true" data-testid="intro">
      <svg className="intro__wave" viewBox={`0 0 ${W} ${H}`}>
        <path ref={echo2Ref} stroke="#cbbda6" strokeWidth="2" opacity="0" />
        <path ref={echo1Ref} stroke="#56624a" strokeWidth="2" opacity="0" />
        <path ref={voiceRef} stroke={`rgb(${SILENT.join(',')})`} strokeWidth="3.5" />
      </svg>
      <div className={`intro__word${showWord ? ' is-visible' : ''}`}>Unmute</div>
      <p className={`intro__tagline${showTagline ? ' is-visible' : ''}`}>
        Say it out loud. Someone's listening.
      </p>
      <span className="intro__skip">Tap anywhere to skip</span>
    </div>
  );
}
