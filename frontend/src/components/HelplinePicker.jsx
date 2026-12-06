import { useEffect, useId, useRef, useState } from 'react';
import { ChevronDown, Globe, Search } from 'lucide-react';
import { HELPLINES, telHref } from '../help/helplines';

const matches = (entry, query) => {
  const q = query.trim().toLowerCase();
  if (!q) return true;
  return (
    entry.country.toLowerCase().includes(q) ||
    entry.emergency.some((e) => e.number.includes(q)) ||
    entry.support.some((s) => s.name.toLowerCase().includes(q) || s.number.includes(q))
  );
};

// A small "Other countries" button that opens a searchable list of emergency and
// support numbers. `placement="up"` opens it above the button (for the footer).
export default function HelplinePicker({ placement = 'down', align = 'center' }) {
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

  const results = HELPLINES.filter((entry) => matches(entry, query));

  return (
    <span className="helplines" ref={rootRef}>
      <button ref={buttonRef} type="button" className="helplines__toggle" aria-expanded={open}
              aria-controls={panelId} onClick={() => setOpen((o) => !o)}>
        <Globe size={14} aria-hidden="true" />
        Other countries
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
            {results.map(({ country, emergency, support }) => (
              <li key={country} className="helplines__item">
                <span className="helplines__country">{country}</span>
                <span className="helplines__numbers">
                  {emergency.map(({ number, label }) => (
                    <span key={number}>
                      <a href={telHref(number)} className="helplines__emergency">{number}</a>
                      {label && <span className="helplines__label"> {label}</span>}
                    </span>
                  ))}
                  {support.map(({ name, number }) => (
                    <span key={name}>
                      <span className="helplines__label">{name} </span>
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
