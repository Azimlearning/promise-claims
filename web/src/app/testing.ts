import { Claim, ClaimPromise, LoginResponse, Role } from './core/api-types';

/** Sample data for tests only. */
export function login(role: Role, change: Partial<LoginResponse> = {}): LoginResponse {
  return {
    accessToken: 'token',
    expiresAt: '2026-12-01T10:00:00Z',
    userId: 'user-1',
    displayName: 'Test user',
    role,
    market: role === 'CLAIMANT' ? null : 'MY',
    ...change,
  };
}

export function claimPromise(change: Partial<ClaimPromise> = {}): ClaimPromise {
  return {
    promiseId: 'promise-1',
    type: 'ACKNOWLEDGE',
    owedBy: 'INSURER',
    openedAt: '2026-11-30T02:00:00Z',
    dueAt: '2026-12-03T10:00:00Z',
    closedAt: null,
    outcome: 'OPEN',
    overdue: false,
    ruleId: 'MY-MOTOR-ACKNOWLEDGE',
    ruleVersion: 1,
    ruleSource: 'Demonstration value',
    ...change,
  };
}

export function claim(change: Partial<Claim> = {}): Claim {
  return {
    claimId: 'claim-1',
    claimNumber: 'CLM-MY-000001',
    version: 3,
    status: 'UNDER_REVIEW',
    market: 'MY',
    line: 'MOTOR',
    incidentDate: '2026-11-29',
    location: 'Main road',
    description: 'A car hit the back of mine',
    reportedAt: '2026-11-30T02:00:00Z',
    officerName: 'Omar',
    reserve: { amount: '5000.00', currency: 'MYR' },
    offer: null,
    infoItems: [],
    promises: [],
    clocks: {
      notifiedAt: '2026-11-30T02:00:00Z',
      stageStartedAt: '2026-11-30T06:00:00Z',
      stageRestarts: 0,
      lastRestartReason: null,
    },
    ...change,
  };
}

/** Finds a button by the start of its text. */
export function button(within: ParentNode, label: string): HTMLButtonElement {
  const found = [...within.querySelectorAll('button')].find((b) => text(b).startsWith(label));
  if (!found) {
    throw new Error(`No button "${label}"`);
  }
  return found;
}

export function text(element: Element | null): string {
  return (element?.textContent ?? '').replace(/\s+/g, ' ').trim();
}

/** Types into the first field that matches, or into the element itself when there is no selector. */
export function type(within: Element, selector: string | null, value: string): void {
  const field = (selector ? within.querySelector(selector) : within) as HTMLInputElement | null;
  if (!field) {
    throw new Error(`No field "${selector}"`);
  }
  field.value = value;
  field.dispatchEvent(new Event(field.tagName === 'SELECT' ? 'change' : 'input'));
}

/** The section with this heading. */
export function section(within: ParentNode, heading: string): Element {
  const found = [...within.querySelectorAll('section')].find((s) => text(s.querySelector('h2')).startsWith(heading));
  if (!found) {
    throw new Error(`No section "${heading}"`);
  }
  return found;
}

/** The summary line of a fold-out form. */
export function summary(within: ParentNode, title: string): HTMLElement {
  const found = [...within.querySelectorAll('summary')].find((s) => text(s) === title);
  if (!found) {
    throw new Error(`No form "${title}"`);
  }
  return found;
}
