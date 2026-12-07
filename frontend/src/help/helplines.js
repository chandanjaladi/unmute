// Emergency and emotional-support numbers by country, for the helpline picker.
// Numbers do change: check them now and then, and point people to findahelpline.com for more.
// `emergency` is what to dial in danger; `support` lists free crisis or listening lines.

/**
 * @typedef {object} Helpline
 * @property {string} code - ISO country code.
 * @property {string} country - Country name in English.
 * @property {{number: string, label?: string}[]} emergency - Numbers to dial in danger; label says
 *   what a number is for when there are several (such as 'ambulance').
 * @property {{name: string, number: string}[]} support - Free crisis or listening lines.
 */

/** @type {Helpline[]} Emergency and support numbers, one entry per country, alphabetical. */
export const HELPLINES = [
  { code: 'AR', country: 'Argentina', emergency: [{ number: '911' }], support: [] },
  { code: 'AU', country: 'Australia', emergency: [{ number: '000' }], support: [{ name: 'Lifeline', number: '13 11 14' }] },
  { code: 'AT', country: 'Austria', emergency: [{ number: '112' }, { number: '144', label: 'ambulance' }], support: [{ name: 'Telefonseelsorge', number: '142' }] },
  { code: 'BD', country: 'Bangladesh', emergency: [{ number: '999' }], support: [] },
  { code: 'BE', country: 'Belgium', emergency: [{ number: '112' }], support: [{ name: 'Zelfmoordlijn', number: '1813' }] },
  { code: 'BR', country: 'Brazil', emergency: [{ number: '192', label: 'ambulance' }, { number: '190', label: 'police' }], support: [{ name: 'CVV', number: '188' }] },
  { code: 'CA', country: 'Canada', emergency: [{ number: '911' }], support: [{ name: 'Suicide Crisis Helpline', number: '988' }] },
  { code: 'CN', country: 'China', emergency: [{ number: '120', label: 'ambulance' }, { number: '110', label: 'police' }], support: [] },
  { code: 'DK', country: 'Denmark', emergency: [{ number: '112' }], support: [{ name: 'Livslinien', number: '70 201 201' }] },
  { code: 'EG', country: 'Egypt', emergency: [{ number: '123', label: 'ambulance' }, { number: '122', label: 'police' }], support: [] },
  { code: 'FI', country: 'Finland', emergency: [{ number: '112' }], support: [{ name: 'MIELI Crisis Helpline', number: '09 2525 0111' }] },
  { code: 'FR', country: 'France', emergency: [{ number: '112' }, { number: '15', label: 'medical' }], support: [{ name: 'Suicide prevention', number: '3114' }] },
  { code: 'DE', country: 'Germany', emergency: [{ number: '112' }], support: [{ name: 'TelefonSeelsorge', number: '0800 111 0 111' }] },
  { code: 'GR', country: 'Greece', emergency: [{ number: '112' }], support: [{ name: 'Klimaka', number: '1018' }] },
  { code: 'HK', country: 'Hong Kong', emergency: [{ number: '999' }], support: [{ name: 'Samaritan Befrienders', number: '2389 2222' }] },
  { code: 'IN', country: 'India', emergency: [{ number: '112' }], support: [{ name: 'Tele‑MANAS', number: '14416' }] },
  { code: 'ID', country: 'Indonesia', emergency: [{ number: '112' }], support: [] },
  { code: 'IE', country: 'Ireland', emergency: [{ number: '112' }, { number: '999' }], support: [{ name: 'Samaritans', number: '116 123' }] },
  { code: 'IL', country: 'Israel', emergency: [{ number: '101', label: 'ambulance' }, { number: '100', label: 'police' }], support: [{ name: 'ERAN', number: '1201' }] },
  { code: 'IT', country: 'Italy', emergency: [{ number: '112' }], support: [] },
  { code: 'JP', country: 'Japan', emergency: [{ number: '119', label: 'ambulance' }, { number: '110', label: 'police' }], support: [] },
  { code: 'KE', country: 'Kenya', emergency: [{ number: '999' }, { number: '112' }], support: [] },
  { code: 'MY', country: 'Malaysia', emergency: [{ number: '999' }], support: [{ name: 'Befrienders KL', number: '03 7627 2929' }] },
  { code: 'MX', country: 'Mexico', emergency: [{ number: '911' }], support: [{ name: 'Línea de la Vida', number: '800 911 2000' }] },
  { code: 'NP', country: 'Nepal', emergency: [{ number: '102', label: 'ambulance' }, { number: '100', label: 'police' }], support: [] },
  { code: 'NL', country: 'Netherlands', emergency: [{ number: '112' }], support: [{ name: '113 Zelfmoordpreventie', number: '113' }] },
  { code: 'NZ', country: 'New Zealand', emergency: [{ number: '111' }], support: [{ name: 'Need to talk?', number: '1737' }] },
  { code: 'NG', country: 'Nigeria', emergency: [{ number: '112' }], support: [] },
  { code: 'NO', country: 'Norway', emergency: [{ number: '113', label: 'medical' }, { number: '112', label: 'police' }], support: [{ name: 'Mental Helse', number: '116 123' }] },
  { code: 'PK', country: 'Pakistan', emergency: [{ number: '1122', label: 'rescue' }, { number: '15', label: 'police' }], support: [] },
  { code: 'PH', country: 'Philippines', emergency: [{ number: '911' }], support: [{ name: 'NCMH Crisis Hotline', number: '1553' }] },
  { code: 'PL', country: 'Poland', emergency: [{ number: '112' }], support: [{ name: 'Telefon zaufania', number: '116 123' }] },
  { code: 'PT', country: 'Portugal', emergency: [{ number: '112' }], support: [{ name: 'SNS 24', number: '808 24 24 24' }] },
  { code: 'SA', country: 'Saudi Arabia', emergency: [{ number: '911' }, { number: '997', label: 'ambulance' }], support: [] },
  { code: 'SG', country: 'Singapore', emergency: [{ number: '995', label: 'ambulance' }, { number: '999', label: 'police' }], support: [{ name: 'SOS', number: '1767' }] },
  { code: 'ZA', country: 'South Africa', emergency: [{ number: '10111', label: 'police' }, { number: '112', label: 'from a mobile' }], support: [{ name: 'SADAG', number: '0800 567 567' }] },
  { code: 'KR', country: 'South Korea', emergency: [{ number: '119', label: 'ambulance' }, { number: '112', label: 'police' }], support: [{ name: 'Suicide prevention', number: '109' }] },
  { code: 'ES', country: 'Spain', emergency: [{ number: '112' }], support: [{ name: 'Línea 024', number: '024' }] },
  { code: 'LK', country: 'Sri Lanka', emergency: [{ number: '1990', label: 'ambulance' }, { number: '119', label: 'police' }], support: [{ name: 'Mental health helpline', number: '1926' }] },
  { code: 'SE', country: 'Sweden', emergency: [{ number: '112' }], support: [{ name: 'Självmordslinjen', number: '90101' }] },
  { code: 'CH', country: 'Switzerland', emergency: [{ number: '112' }, { number: '144', label: 'ambulance' }], support: [{ name: 'Die Dargebotene Hand', number: '143' }] },
  { code: 'TH', country: 'Thailand', emergency: [{ number: '1669', label: 'medical' }, { number: '191', label: 'police' }], support: [{ name: 'Mental health hotline', number: '1323' }] },
  { code: 'TR', country: 'Turkey', emergency: [{ number: '112' }], support: [] },
  { code: 'AE', country: 'United Arab Emirates', emergency: [{ number: '998', label: 'ambulance' }, { number: '999', label: 'police' }], support: [] },
  { code: 'GB', country: 'United Kingdom', emergency: [{ number: '999' }, { number: '112' }], support: [{ name: 'Samaritans', number: '116 123' }] },
  { code: 'US', country: 'United States', emergency: [{ number: '911' }], support: [{ name: 'Suicide & Crisis Lifeline', number: '988' }] },
  { code: 'VN', country: 'Vietnam', emergency: [{ number: '115', label: 'ambulance' }, { number: '113', label: 'police' }], support: [] },
];

// Country names that read better with "the" in a sentence: "in the United States".
const WITH_THE = new Set(['United States', 'United Kingdom', 'United Arab Emirates', 'Netherlands', 'Philippines']);
/**
 * "in" plus a country name, with "the" where English needs it.
 *
 * @param {string} country - The country name.
 * @returns {string} Such as "in India" or "in the United States".
 */
export const inCountry = (country) => `in ${WITH_THE.has(country) ? 'the ' : ''}${country}`;

/**
 * Finds a country's numbers.
 *
 * @param {string | null} code - An ISO country code.
 * @returns {Helpline | null} The country's entry, or null if there's none (or no code).
 */
export const findHelpline = (code) => HELPLINES.find((h) => h.code === code) ?? null;

/**
 * A link that dials a number.
 *
 * @param {string} number - A phone number as written, such as "116 123".
 * @returns {string} A tel: link with only digits and +, such as "tel:116123".
 */
export const telHref = (number) => `tel:${number.replace(/[^\d+]/g, '')}`;
