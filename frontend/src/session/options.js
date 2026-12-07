// What someone can choose when booking a session, and what it costs.
// Prices mirror backend Pricing.java; the server's amount is the one that counts.

// `native` is the language's own name, shown under the English one and searchable.
// `code` is its language code, matched against the browser's languages.
/**
 * @typedef {object} Language
 * @property {string} name - The English name, also what's sent to the server.
 * @property {string} code - The language code, such as 'te' or 'kok'.
 * @property {string} native - The language's own name, in its own script.
 */

/** @type {Language[]} Every language a session can be in. */
export const LANGUAGES = [
  // South Asia
  { name: 'Telugu', code: 'te', native: 'తెలుగు' },
  { name: 'Hindi', code: 'hi', native: 'हिन्दी' },
  { name: 'English', code: 'en', native: 'English' },
  { name: 'Tamil', code: 'ta', native: 'தமிழ்' },
  { name: 'Kannada', code: 'kn', native: 'ಕನ್ನಡ' },
  { name: 'Malayalam', code: 'ml', native: 'മലയാളം' },
  { name: 'Bengali', code: 'bn', native: 'বাংলা' },
  { name: 'Marathi', code: 'mr', native: 'मराठी' },
  { name: 'Gujarati', code: 'gu', native: 'ગુજરાતી' },
  { name: 'Punjabi', code: 'pa', native: 'ਪੰਜਾਬੀ' },
  { name: 'Odia', code: 'or', native: 'ଓଡ଼ିଆ' },
  { name: 'Urdu', code: 'ur', native: 'اردو' },
  { name: 'Assamese', code: 'as', native: 'অসমীয়া' },
  { name: 'Konkani', code: 'kok', native: 'कोंकणी' },
  { name: 'Maithili', code: 'mai', native: 'मैथिली' },
  { name: 'Sindhi', code: 'sd', native: 'سنڌي' },
  { name: 'Kashmiri', code: 'ks', native: 'کٲشُر' },
  { name: 'Nepali', code: 'ne', native: 'नेपाली' },
  // World
  { name: 'Arabic', code: 'ar', native: 'العربية' },
  { name: 'Chinese (Mandarin)', code: 'zh', native: '中文' },
  { name: 'French', code: 'fr', native: 'Français' },
  { name: 'German', code: 'de', native: 'Deutsch' },
  { name: 'Indonesian', code: 'id', native: 'Bahasa Indonesia' },
  { name: 'Italian', code: 'it', native: 'Italiano' },
  { name: 'Japanese', code: 'ja', native: '日本語' },
  { name: 'Korean', code: 'ko', native: '한국어' },
  { name: 'Portuguese', code: 'pt', native: 'Português' },
  { name: 'Russian', code: 'ru', native: 'Русский' },
  { name: 'Sinhala', code: 'si', native: 'සිංහල' },
  { name: 'Spanish', code: 'es', native: 'Español' },
  { name: 'Swahili', code: 'sw', native: 'Kiswahili' },
  { name: 'Tagalog', code: 'tl', native: 'Tagalog' },
  { name: 'Turkish', code: 'tr', native: 'Türkçe' },
  { name: 'Vietnamese', code: 'vi', native: 'Tiếng Việt' },
];


/**
 * Looks up a language by its English name.
 *
 * @param {string} name - The English name.
 * @returns {Language | undefined} The language, or undefined if it isn't offered.
 */
export const findLanguage = (name) => LANGUAGES.find((l) => l.name === name);

export const DURATIONS = [5, 10, 15, 20, 25, 30, 35, 40, 45, 50, 55, 60]; // minutes
export const EXTENSIONS = [5, 10, 15]; // minutes that can be added during a session
export const MAX_TOTAL_MINUTES = 120;

export const DEFAULT_DURATION = 30;

// Demo prices: there is no payment processing yet.
export const BLOCK_PRICE = 0.99; // per 5 minutes
export const SERVICE_FEE = 0.5; // once per session
// Talk for less than this share of the time you booked and nothing is charged.
export const FREE_PERCENT = 15;
/** Length of the free window in whole seconds (30 min booked gives 270 s, so 4:30). */
/**
 * How long the free window is for a booking.
 *
 * @param {number} bookedMinutes - Minutes booked at checkout.
 * @returns {number} Whole seconds (30 min gives 270, so 4:30).
 */
export const freeSeconds = (bookedMinutes) => Math.floor((bookedMinutes * 60 * FREE_PERCENT) / 100);

/**
 * How many 5-minute blocks a number of minutes takes, rounding up.
 *
 * @param {number} minutes - The minutes.
 * @returns {number} The number of blocks.
 */
const blocks = (minutes) => Math.ceil(minutes / 5);
/**
 * What a booking costs: the time plus the service fee. The server's amount is the one that counts.
 *
 * @param {number} minutes - Minutes booked.
 * @returns {number} The price in dollars.
 */
export const sessionPrice = (minutes) => blocks(minutes) * BLOCK_PRICE + SERVICE_FEE;
/**
 * What extra time costs. There's no second service fee.
 *
 * @param {number} minutes - Minutes to add.
 * @returns {number} The price in dollars.
 */
export const extensionPrice = (minutes) => blocks(minutes) * BLOCK_PRICE;

/**
 * Shows an amount of dollars as a price.
 *
 * @param {number} amount - Dollars.
 * @returns {string} Such as "$6.44".
 */
export const formatPrice = (amount) => `$${amount.toFixed(2)}`;
/**
 * Shows an amount of cents as a price.
 *
 * @param {number} cents - Cents.
 * @returns {string} Such as "$6.44".
 */
export const formatCents = (cents) => formatPrice(cents / 100);

/**
 * Shows a length of time in words.
 *
 * @param {number} totalSeconds - Whole seconds.
 * @returns {string} Such as "4 min 30 s", "2 min" or "45 s".
 */
export function formatSpan(totalSeconds) {
  const m = Math.floor(totalSeconds / 60);
  const s = totalSeconds % 60;
  if (!m) return `${s} s`;
  return s ? `${m} min ${s} s` : `${m} min`;
}

/**
 * Shows a length of time as a countdown clock.
 *
 * @param {number} totalSeconds - Whole seconds.
 * @returns {string} Such as "4:30".
 */
export function formatClock(totalSeconds) {
  const m = Math.floor(totalSeconds / 60);
  return `${m}:${String(totalSeconds % 60).padStart(2, '0')}`;
}

// Letters from any script, single spaces between words. Blank means anonymous.
export const NAME_PATTERN = /^[\p{L}\p{M}]+( [\p{L}\p{M}]+)*$/u;
