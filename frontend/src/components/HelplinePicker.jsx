import { useEffect, useId, useRef, useState } from 'react';
import { Check, ChevronDown, Globe, Search } from 'lucide-react';
import { HELPLINES, telHref } from '../help/helplines';
import { chooseCountry, useCountry } from '../locale/country';

const matches = (entry, query) => {
  const q = query.trim().toLowerCase();
  if (!q) return true;
  return (
    entry.country.toLowerCase().includes(q) ||
    entry.emergency.some((e) => e.number.includes(q)) ||
    entry.support.some((s) => s.name.toLowerCase().includes(q) || s.number.includes(q))
  );
};

// A small button that opens a searchable list of emergency and support numbers by country.
// Your country comes first, and any row can be set as your country if the guess was wrong.
// `placement="up"` opens it above the button (for the footer).
export default function HelplinePicker({ label = 'Other countries', placement = 'down', align = 'center' }) {
  const country = useCountry();
  const [open, setOpen] = useState(false);
  const [query, setQuery] = useState('');
  const rootRef = useRef(null);
  const buttonRef = useRef(null);
  const searchRef = useRef(null);
  const panelId = useId();

  useEffect(() => {
    if (!open) return undefined;
    searchRef.current?.focus();
    const onPointerDown = (e) => {
      if (!rootRef.current?.contains(e.target)) setOpen(false);
    };
    document.addEventListener('pointerdown', onPointerDown);
    return () => document.removeEventListener('pointerdown', onPointerDown);
  }, [open]);

  const close = () => {
    setOpen(false);
    buttonRef.current?.focus();
  };

  const results = HELPLINES.filter((entry) => matches(entry, query)).sort(
    (a, b) => (b.code === country) - (a.code === country),
  );

  return (
    <span className="helplines" ref={rootRef}>
      <button ref={buttonRef} type="button" className="helplines__toggle" aria-expanded={open}
              aria-controls={panelId} onClick={() => setOpen((o) => !o)}>
        <Globe size={14} aria-hidden="true" />
        {label}
        <ChevronDown size={14} aria-hidden="true" className="helplines__chevron" />
      </button>

      {open && (
        <div id={panelId} role="dialog" aria-label="Helplines by country"
             className={`helplines__panel helplines__panel--${placement} helplines__panel--${align}`}
             onKeyDown={(e) => e.key === 'Escape' && close()}>
          <label className="helplines__search">
            <Search size={16} aria-hidden="true" />
            <span className="sr-only">Search countries</span>
            <input ref={searchRef} type="search" placeholder="Search a country" value={query}
                   onChange={(e) => setQuery(e.target.value)} />
          </label>

          <ul className="helplines__list" aria-label="Countries">
            {results.map(({ code, country: name, emergency, support }) => (
              <li key={code} className={`helplines__item${code === country ? ' helplines__item--mine' : ''}`}>
                <span className="helplines__head">
                  <span className="helplines__country">{name}</span>
                  {code === country ? (
                    <span className="helplines__mine"><Check size={13} aria-hidden="true" /> Your country</span>
                  ) : (
                    <button type="button" className="helplines__choose" onClick={() => chooseCountry(code)}>
                      This is my country<span className="sr-only">: {name}</span>
                    </button>
                  )}
                </span>
                <span className="helplines__numbers">
                  {emergency.map(({ number, label: what }) => (
                    <span key={number}>
                      <a href={telHref(number)} className="helplines__emergency">{number}</a>
                      {what && <span className="helplines__label"> {what}</span>}
                    </span>
                  ))}
                  {support.map(({ name: line, number }) => (
                    <span key={line}>
                      <span className="helplines__label">{line} </span>
                      <a href={telHref(number)}>{number}</a>
                    </span>
                  ))}
                </span>
              </li>
            ))}
            {results.length === 0 && <li className="helplines__empty">No country matches “{query.trim()}”.</li>}
          </ul>

          <p className="helplines__more">
            Not listed? <a href="https://findahelpline.com" target="_blank" rel="noreferrer">findahelpline.com</a>
          </p>
        </div>
      )}
    </span>
  );
}
