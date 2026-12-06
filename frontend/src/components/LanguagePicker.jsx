import { useEffect, useRef, useState } from 'react';
import { ChevronDown, Search } from 'lucide-react';
import { LANGUAGES, POPULAR_LANGUAGES, findLanguage } from '../session/options';

const matches = ({ name, native }, query) => {
  const q = query.trim().toLowerCase();
  return !q || name.toLowerCase().includes(q) || native.toLowerCase().includes(q);
};

function Chip({ language, checked, onSelect }) {
  return (
    <button type="button" role="radio" aria-checked={checked} aria-label={language.name} className="chip chip--lang"
            onClick={() => onSelect(language.name)}>
      <span>{language.name}</span>
      {language.native !== language.name && (
        <span className="chip__native" aria-hidden="true">{language.native}</span>
      )}
    </button>
  );
}

// Quick picks for the common languages, plus a searchable list of every language.
// A language picked from the list joins the quick picks so the choice stays visible.
export default function LanguagePicker({ value, onChange }) {
  const [showAll, setShowAll] = useState(false);
  const [query, setQuery] = useState('');
  const searchRef = useRef(null);

  useEffect(() => {
    if (showAll) searchRef.current?.focus();
  }, [showAll]);

  const quick = POPULAR_LANGUAGES.includes(value) ? POPULAR_LANGUAGES : [...POPULAR_LANGUAGES.slice(0, 5), value];
  const results = LANGUAGES.filter((l) => matches(l, query));

  const pick = (name) => {
    onChange(name);
    setShowAll(false);
    setQuery('');
  };

  return (
    <div className="langs">
      <div className="chips" role="radiogroup" aria-label="Language">
        {quick.map((name) => (
          <Chip key={name} language={findLanguage(name)} checked={value === name} onSelect={onChange} />
        ))}
      </div>

      <button type="button" className="langs__more" aria-expanded={showAll} onClick={() => setShowAll((s) => !s)}>
        {showAll ? 'Fewer languages' : `More languages (${LANGUAGES.length})`}
        <ChevronDown size={16} aria-hidden="true" className="langs__chevron" />
      </button>

      {showAll && (
        <div className="langs__all">
          <label className="langs__search">
            <Search size={16} aria-hidden="true" />
            <span className="sr-only">Search languages</span>
            <input ref={searchRef} type="search" placeholder="Search in English or your script" value={query}
                   onChange={(e) => setQuery(e.target.value)}
                   onKeyDown={(e) => {
                     // Enter picks the only match instead of submitting the form.
                     if (e.key === 'Enter') {
                       e.preventDefault();
                       if (results.length === 1) pick(results[0].name);
                     }
                   }} />
          </label>
          <div className="langs__list" role="radiogroup" aria-label="All languages">
            {results.map((l) => (
              <button key={l.name} type="button" role="radio" aria-checked={value === l.name}
                      aria-label={l.name} className="langs__option" onClick={() => pick(l.name)}>
                <span>{l.name}</span>
                <span className="chip__native" aria-hidden="true">{l.native !== l.name ? l.native : ''}</span>
              </button>
            ))}
            {results.length === 0 && <p className="muted">No language matches “{query.trim()}”.</p>}
          </div>
        </div>
      )}
    </div>
  );
}
