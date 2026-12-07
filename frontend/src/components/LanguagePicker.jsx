import { useEffect, useRef, useState } from 'react';
import { ChevronDown, Search } from 'lucide-react';
import { preferredLanguages } from '../locale/languages';
import { LANGUAGES, findLanguage } from '../session/options';

/**
 * Whether a language matches what was typed in the search box, in English or in its own script.
 *
 * @param {import('../session/options').Language} language - The language.
 * @param {string} query - What was typed.
 * @returns {boolean} True if it matches, or the search is empty.
 */
const matches = ({ name, native }, query) => {
  const q = query.trim().toLowerCase();
  return !q || name.toLowerCase().includes(q) || native.toLowerCase().includes(q);
};

/**
 * One quick-pick language: its English name with its own name underneath.
 *
 * @param {object} props
 * @param {import('../session/options').Language} props.language - The language.
 * @param {boolean} props.checked - Whether it's selected.
 * @param {'radio' | 'checkbox'} props.role - Radio for a single choice, checkbox for several.
 * @param {(name: string) => void} props.onSelect - Called with the language's name when clicked.
 * @returns {import('react').ReactElement} The chip.
 */
function Chip({ language, checked, role, onSelect }) {
  return (
    <button type="button" role={role} aria-checked={checked} aria-label={language.name} className="chip chip--lang"
            onClick={() => onSelect(language.name)}>
      <span>{language.name}</span>
      {language.native !== language.name && (
        <span className="chip__native" aria-hidden="true">{language.native}</span>
      )}
    </button>
  );
}

/**
 * Quick picks for the person's likely languages, plus a searchable list of every language. Anything
 * picked from the list joins the quick picks so it stays visible.
 *
 * @param {object} props
 * @param {string | string[]} props.value - The selected language's name, or names with `multiple`.
 * @param {(value: string | string[]) => void} props.onChange - Called with the new selection.
 * @param {boolean} [props.multiple=false] - Allow choosing several languages (companions); each one toggles.
 * @param {string} [props.label='Language'] - The accessible name of the quick picks.
 * @returns {import('react').ReactElement} The picker.
 */
export default function LanguagePicker({ value, onChange, multiple = false, label = 'Language' }) {
  const [showAll, setShowAll] = useState(false);
  const [query, setQuery] = useState('');
  const searchRef = useRef(null);

  useEffect(() => {
    if (showAll) searchRef.current?.focus();
  }, [showAll]);

  // The person's likely languages (from the browser and where they are), worked out once.
  const [popular] = useState(preferredLanguages);
  const selected = multiple ? value : [value];
  /**
   * Whether a language is selected.
   *
   * @param {string} name - The language's name.
   * @returns {boolean} True if selected.
   */
  const isChecked = (name) => selected.includes(name);
  const extra = selected.filter((name) => !popular.includes(name));
  const quick = multiple
    ? [...popular, ...extra]
    : extra.length ? [...popular.slice(0, popular.length - 1), ...extra] : popular;
  const results = LANGUAGES.filter((l) => matches(l, query));
  const role = multiple ? 'checkbox' : 'radio';

  /**
   * Selects a language; with `multiple`, adds it or removes it.
   *
   * @param {string} name - The language's name.
   */
  const toggle = (name) => {
    if (!multiple) return onChange(name);
    return onChange(isChecked(name) ? value.filter((n) => n !== name) : [...value, name]);
  };

  /**
   * Picks a language from the full list. With a single choice, the list closes and the search clears.
   *
   * @param {string} name - The language's name.
   */
  const pickFromList = (name) => {
    toggle(name);
    if (!multiple) {
      setShowAll(false);
      setQuery('');
    }
  };

  return (
    <div className="langs">
      <div className="chips" role={multiple ? 'group' : 'radiogroup'} aria-label={label}>
        {quick.map((name) => (
          <Chip key={name} language={findLanguage(name)} checked={isChecked(name)} role={role} onSelect={toggle} />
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
                       if (results.length === 1) pickFromList(results[0].name);
                     }
                   }} />
          </label>
          <div className="langs__list" role={multiple ? 'group' : 'radiogroup'} aria-label="All languages">
            {results.map((l) => (
              <button key={l.name} type="button" role={role} aria-checked={isChecked(l.name)}
                      aria-label={l.name} className="langs__option" onClick={() => pickFromList(l.name)}>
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
