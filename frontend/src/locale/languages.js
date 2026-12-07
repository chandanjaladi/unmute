import { LANGUAGES } from '../session/options';
import { detectCountry } from './country';

// Which languages to offer first: the ones this browser is set to, then the ones most spoken
// where the person is, then the world's most spoken. Everything else is one search away.

const QUICK_COUNT = 6;

const WORLD = ['English', 'Spanish', 'Hindi', 'Arabic', 'Chinese (Mandarin)', 'French'];

const BY_COUNTRY = {
  IN: ['Hindi', 'English', 'Bengali', 'Telugu', 'Marathi', 'Tamil'],
  PK: ['Urdu', 'English', 'Punjabi', 'Sindhi'],
  BD: ['Bengali', 'English'],
  LK: ['Sinhala', 'Tamil', 'English'],
  NP: ['Nepali', 'Maithili', 'Hindi', 'English'],
  AE: ['Arabic', 'English', 'Hindi', 'Urdu'],
  SA: ['Arabic', 'English'],
  EG: ['Arabic', 'English'],
  CN: ['Chinese (Mandarin)', 'English'],
  HK: ['Chinese (Mandarin)', 'English'],
  JP: ['Japanese', 'English'],
  KR: ['Korean', 'English'],
  ID: ['Indonesian', 'English'],
  MY: ['English', 'Chinese (Mandarin)', 'Tamil'],
  SG: ['English', 'Chinese (Mandarin)', 'Tamil'],
  PH: ['Tagalog', 'English'],
  VN: ['Vietnamese', 'English'],
  TR: ['Turkish', 'English'],
  KE: ['Swahili', 'English'],
  BR: ['Portuguese', 'Spanish', 'English'],
  PT: ['Portuguese', 'English'],
  MX: ['Spanish', 'English'],
  AR: ['Spanish', 'English'],
  ES: ['Spanish', 'English'],
  FR: ['French', 'English', 'Arabic'],
  BE: ['French', 'English', 'German'],
  CH: ['German', 'French', 'Italian', 'English'],
  DE: ['German', 'English', 'Turkish'],
  AT: ['German', 'English'],
  IT: ['Italian', 'English'],
  CA: ['English', 'French'],
  US: ['English', 'Spanish'],
};

const byCode = (code) => LANGUAGES.find((l) => l.code === code.toLowerCase())?.name;

function browserLanguages() {
  const tags = navigator.languages?.length ? navigator.languages : [navigator.language || 'en'];
  return tags
    .map((tag) => {
      try {
        return byCode(new Intl.Locale(tag).language);
      } catch {
        return undefined;
      }
    })
    .filter(Boolean);
}

/** The quick-pick languages for this person, most likely first. */
export function preferredLanguages() {
  const ordered = [...browserLanguages(), ...(BY_COUNTRY[detectCountry()] ?? []), ...WORLD];
  return [...new Set(ordered)].slice(0, QUICK_COUNT);
}

/** The language to pre-select: the person's most likely one. */
export const defaultLanguage = () => preferredLanguages()[0];
