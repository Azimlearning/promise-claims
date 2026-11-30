import { Money } from './api-types';

// Money is handled as text only, because a floating point number cannot hold every amount exactly.

export function formatMoney(money: Money): string {
  return `${money.currency} ${formatAmount(money.amount)}`;
}

/** 1234567.80 becomes 1,234,567.80. Anything unexpected is shown unchanged. */
export function formatAmount(amount: string): string {
  const parts = /^(\d+)(\.\d+)?$/.exec(amount);
  if (!parts) {
    return amount;
  }
  const grouped = parts[1].replace(/\B(?=(\d{3})+$)/g, ',');
  return grouped + (parts[2] ?? '');
}

/** Turns typed text into the contract format (5000.00), or null if it is not a positive amount. */
export function toAmount(typed: string): string | null {
  const parts = /^(\d+|\d{1,3}(?:,\d{3})+)(?:\.(\d{1,2}))?$/.exec(typed.trim());
  if (!parts) {
    return null;
  }
  const whole = parts[1].replaceAll(',', '').replace(/^0+(?=\d)/, '');
  const cents = (parts[2] ?? '').padEnd(2, '0');
  if (whole.length > 15 || (whole === '0' && cents === '00')) {
    return null;
  }
  return `${whole}.${cents}`;
}
