/**
 * The Unmute mark: a voice line that's quiet at the edges and alive in the middle, the same idea as
 * the intro animation.
 *
 * @param {object} props
 * @param {number} [props.size=20] - Width and height in pixels.
 * @returns {import('react').ReactElement} The SVG mark, in the current text color.
 */
export function WaveMark({ size = 20 }) {
  return (
    <svg width={size} height={size} viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <path
        d="M2.5 12c1.6 0 2.1-.2 3-1.8.9-1.7 1.6-4.7 3-4.7s2 4.3 3.5 10.6c.9 3.6 1.8 4.1 2.9 1.1 1-2.7 1.8-7.4 3.2-7.4 1.2 0 1.5 2.2 3.4 2.2"
        stroke="currentColor"
        strokeWidth="2.2"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
    </svg>
  );
}

/**
 * The logo for the top bar: the mark in its rounded tile, and the name.
 *
 * @returns {import('react').ReactElement} The logo.
 */
export default function Logo() {
  return (
    <>
      <span className="brand__mark">
        <WaveMark />
      </span>
      <span className="brand__name">Unmute</span>
    </>
  );
}
