import { useSyncExternalStore } from 'react';

// Where is this person likely to be, so crisis numbers and languages fit them?
// 1. A country they picked themselves (kept on this device).
// 2. The device's time zone, which follows its location setting.
// 3. The region in the browser's language (en-IN -> IN).
// It all happens in the browser; nothing is sent anywhere.

const STORAGE_KEY = 'unmute_country';
const CHANGE_EVENT = 'unmute-country';

// Time zones that pin down a country. Only countries Unmute has numbers or languages for.
const ZONES = {
  IN: ['Asia/Kolkata', 'Asia/Calcutta'],
  US: ['America/New_York', 'America/Chicago', 'America/Denver', 'America/Los_Angeles', 'America/Phoenix',
    'America/Anchorage', 'America/Detroit', 'America/Boise', 'Pacific/Honolulu', 'America/Indiana/Indianapolis',
    'America/Kentucky/Louisville'],
  CA: ['America/Toronto', 'America/Vancouver', 'America/Edmonton', 'America/Winnipeg', 'America/Halifax',
    'America/St_Johns', 'America/Regina'],
  GB: ['Europe/London'],
  IE: ['Europe/Dublin'],
  AU: ['Australia/Sydney', 'Australia/Melbourne', 'Australia/Brisbane', 'Australia/Perth', 'Australia/Adelaide',
    'Australia/Hobart', 'Australia/Darwin'],
  NZ: ['Pacific/Auckland'],
  AR: ['America/Buenos_Aires', 'America/Argentina/Buenos_Aires', 'America/Argentina/Cordoba'],
  BR: ['America/Sao_Paulo', 'America/Manaus', 'America/Fortaleza', 'America/Recife', 'America/Bahia', 'America/Belem'],
  MX: ['America/Mexico_City', 'America/Monterrey', 'America/Tijuana', 'America/Cancun', 'America/Merida'],
  AT: ['Europe/Vienna'],
  BE: ['Europe/Brussels'],
  CH: ['Europe/Zurich'],
  DE: ['Europe/Berlin'],
  DK: ['Europe/Copenhagen'],
  ES: ['Europe/Madrid', 'Atlantic/Canary'],
  FI: ['Europe/Helsinki'],
  FR: ['Europe/Paris'],
  GR: ['Europe/Athens'],
  IT: ['Europe/Rome'],
  NL: ['Europe/Amsterdam'],
  NO: ['Europe/Oslo'],
  PL: ['Europe/Warsaw'],
  PT: ['Europe/Lisbon'],
  SE: ['Europe/Stockholm'],
  TR: ['Europe/Istanbul'],
  AE: ['Asia/Dubai'],
  SA: ['Asia/Riyadh'],
  IL: ['Asia/Jerusalem', 'Asia/Tel_Aviv'],
  EG: ['Africa/Cairo'],
  KE: ['Africa/Nairobi'],
  NG: ['Africa/Lagos'],
  ZA: ['Africa/Johannesburg'],
  PK: ['Asia/Karachi'],
  BD: ['Asia/Dhaka'],
  LK: ['Asia/Colombo'],
  NP: ['Asia/Kathmandu', 'Asia/Katmandu'],
  CN: ['Asia/Shanghai', 'Asia/Urumqi'],
  HK: ['Asia/Hong_Kong'],
  JP: ['Asia/Tokyo'],
  KR: ['Asia/Seoul'],
  SG: ['Asia/Singapore'],
  MY: ['Asia/Kuala_Lumpur'],
  ID: ['Asia/Jakarta', 'Asia/Makassar', 'Asia/Jayapura', 'Asia/Pontianak'],
  PH: ['Asia/Manila'],
  TH: ['Asia/Bangkok'],
  VN: ['Asia/Ho_Chi_Minh', 'Asia/Saigon'],
};
const COUNTRY_BY_ZONE = Object.fromEntries(
  Object.entries(ZONES).flatMap(([code, zones]) => zones.map((zone) => [zone, code])),
);

function fromTimeZone() {
  try {
    return COUNTRY_BY_ZONE[Intl.DateTimeFormat().resolvedOptions().timeZone] ?? null;
  } catch {
    return null;
  }
}

function fromLanguage() {
  for (const tag of navigator.languages?.length ? navigator.languages : [navigator.language]) {
    try {
      const region = new Intl.Locale(tag).region;
      if (region) return region;
    } catch {
      // Not a valid language tag; try the next.
    }
  }
  return null;
}

function chosen() {
  try {
    return localStorage.getItem(STORAGE_KEY);
  } catch {
    return null;
  }
}

/** The person's country as an ISO code ('IN', 'US', ...), or null if there's no telling. */
export function detectCountry() {
  return chosen() || fromTimeZone() || fromLanguage();
}

/** Remember a country the person picked themselves; null goes back to guessing. */
export function chooseCountry(code) {
  try {
    if (code) localStorage.setItem(STORAGE_KEY, code);
    else localStorage.removeItem(STORAGE_KEY);
  } catch {
    // Private mode: it just won't be remembered.
  }
  window.dispatchEvent(new Event(CHANGE_EVENT));
}

function subscribe(onChange) {
  window.addEventListener(CHANGE_EVENT, onChange);
  window.addEventListener('storage', onChange);
  return () => {
    window.removeEventListener(CHANGE_EVENT, onChange);
    window.removeEventListener('storage', onChange);
  };
}

/** The person's country, updating everywhere when they pick a different one. */
export function useCountry() {
  return useSyncExternalStore(subscribe, detectCountry, () => null);
}
