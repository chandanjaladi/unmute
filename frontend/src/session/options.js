// What someone can choose when booking a session, and what it costs.
// Prices mirror backend Pricing.java; the server's amount is the one that counts.

// `native` is the language's own name, shown under the English one and searchable.
export const LANGUAGES = [
  // India
  { name: 'Telugu', native: 'తెలుగు' },
  { name: 'Hindi', native: 'हिन्दी' },
  { name: 'English', native: 'English' },
  { name: 'Tamil', native: 'தமிழ்' },
  { name: 'Kannada', native: 'ಕನ್ನಡ' },
  { name: 'Malayalam', native: 'മലയാളം' },
  { name: 'Bengali', native: 'বাংলা' },
  { name: 'Marathi', native: 'मराठी' },
  { name: 'Gujarati', native: 'ગુજરાતી' },
  { name: 'Punjabi', native: 'ਪੰਜਾਬੀ' },
  { name: 'Odia', native: 'ଓଡ଼ିଆ' },
  { name: 'Urdu', native: 'اردو' },
  { name: 'Assamese', native: 'অসমীয়া' },
  { name: 'Konkani', native: 'कोंकणी' },
  { name: 'Maithili', native: 'मैथिली' },
  { name: 'Sindhi', native: 'سنڌي' },
  { name: 'Kashmiri', native: 'کٲشُر' },
  { name: 'Nepali', native: 'नेपाली' },
  // World
  { name: 'Arabic', native: 'العربية' },
  { name: 'Chinese (Mandarin)', native: '中文' },
  { name: 'French', native: 'Français' },
  { name: 'German', native: 'Deutsch' },
  { name: 'Indonesian', native: 'Bahasa Indonesia' },
  { name: 'Italian', native: 'Italiano' },
  { name: 'Japanese', native: '日本語' },
  { name: 'Korean', native: '한국어' },
  { name: 'Portuguese', native: 'Português' },
  { name: 'Russian', native: 'Русский' },
  { name: 'Sinhala', native: 'සිංහල' },
  { name: 'Spanish', native: 'Español' },
  { name: 'Swahili', native: 'Kiswahili' },
  { name: 'Tagalog', native: 'Tagalog' },
  { name: 'Turkish', native: 'Türkçe' },
  { name: 'Vietnamese', native: 'Tiếng Việt' },
];

// Shown as quick picks; everything else is one search away.
export const POPULAR_LANGUAGES = ['Telugu', 'Hindi', 'English', 'Tamil', 'Kannada', 'Malayalam'];

export const findLanguage = (name) => LANGUAGES.find((l) => l.name === name);

export const DURATIONS = [5, 10, 15, 20, 25, 30, 35, 40, 45, 50, 55, 60]; // minutes
export const EXTENSIONS = [5, 10, 15]; // minutes that can be added during a session
export const MAX_TOTAL_MINUTES = 120;

export const DEFAULT_LANGUAGE = 'Telugu';
export const DEFAULT_DURATION = 30;

// Demo prices: there is no payment processing yet.
export const BLOCK_PRICE = 0.99; // per 5 minutes
export const SERVICE_FEE = 0.5; // once per session
// End inside this many minutes and nothing is charged.
export const FREE_MINUTES = 5;

const blocks = (minutes) => Math.ceil(minutes / 5);
export const sessionPrice = (minutes) => blocks(minutes) * BLOCK_PRICE + SERVICE_FEE;
export const extensionPrice = (minutes) => blocks(minutes) * BLOCK_PRICE;

export const formatPrice = (amount) => `$${amount.toFixed(2)}`;
export const formatCents = (cents) => formatPrice(cents / 100);

// Letters from any script, single spaces between words. Blank means anonymous.
export const NAME_PATTERN = /^[\p{L}\p{M}]+( [\p{L}\p{M}]+)*$/u;
