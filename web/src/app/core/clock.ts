import { InjectionToken } from '@angular/core';

/** The only source of "now", so tests can set the time. */
export const CLOCK = new InjectionToken<() => Date>('clock', { providedIn: 'root', factory: () => () => new Date() });

const DAY = 24 * 60 * 60 * 1000;

export function wholeDaysBetween(from: string, now: Date): number {
  return Math.max(0, Math.floor((now.getTime() - Date.parse(from)) / DAY));
}

const instant = new Intl.DateTimeFormat('en-GB', {
  day: 'numeric', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit', timeZoneName: 'short',
});
const day = new Intl.DateTimeFormat('en-GB', { day: 'numeric', month: 'short', year: 'numeric', timeZone: 'UTC' });

/** An instant in the reader's own time zone, with the zone named so it cannot be misread. */
export function formatInstant(iso: string): string {
  const time = new Date(iso);
  return Number.isNaN(time.getTime()) ? iso : instant.format(time);
}

/** A calendar date such as 2026-11-30. It has no time zone, so it must never shift by a day. */
export function formatDay(iso: string): string {
  const time = new Date(`${iso}T00:00:00Z`);
  return Number.isNaN(time.getTime()) ? iso : day.format(time);
}
