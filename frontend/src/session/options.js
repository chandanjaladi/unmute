// What a speaker can choose when creating a session.
export const LANGUAGES = ['Telugu', 'Hindi', 'English', 'Tamil'];
export const DURATIONS = [5, 10, 15, 20, 25, 30, 35, 40, 45, 50, 55, 60]; // minutes

export const DEFAULT_LANGUAGE = 'Telugu';
export const DEFAULT_DURATION = 30;

// Demo prices carried over from the original payment page. There is no payment
// processing yet; change these once real pricing exists.
export const BASE_PRICE = 4.99;
export const SERVICE_FEE = 0.5;

export const formatPrice = (amount) => `$${amount.toFixed(2)}`;
