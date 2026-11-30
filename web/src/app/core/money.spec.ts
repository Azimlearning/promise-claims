import { formatAmount, formatMoney, toAmount } from './money';

describe('money', () => {
  it('groups thousands and keeps the currency', () => {
    expect(formatMoney({ amount: '1234567.80', currency: 'MYR' })).toBe('MYR 1,234,567.80');
    expect(formatMoney({ amount: '999.00', currency: 'SGD' })).toBe('SGD 999.00');
    expect(formatMoney({ amount: '0.05', currency: 'SGD' })).toBe('SGD 0.05');
  });

  it('keeps every digit of an amount too large for a floating point number', () => {
    expect(formatMoney({ amount: '999999999999999.99', currency: 'MYR' })).toBe('MYR 999,999,999,999,999.99');
    expect(toAmount('999999999999999.99')).toBe('999999999999999.99');
  });

  it('shows an amount it does not understand unchanged', () => {
    expect(formatAmount('n/a')).toBe('n/a');
  });

  it('turns typed text into the contract format without arithmetic', () => {
    expect(toAmount('5000')).toBe('5000.00');
    expect(toAmount(' 5000.5 ')).toBe('5000.50');
    expect(toAmount('5,000.50')).toBe('5000.50');
    expect(toAmount('1,234,567')).toBe('1234567.00');
    expect(toAmount('007')).toBe('7.00');
  });

  it.each(['', 'abc', '-5', '1.234', '1e3', '1234567890123456', '5.', '.5', '5,0', '1,00,000', '0', '0.00'])(
    'refuses "%s"',
    (text) => expect(toAmount(text)).toBeNull(),
  );
});
