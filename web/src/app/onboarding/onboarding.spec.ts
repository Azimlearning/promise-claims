import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { App } from '../app';
import { Session } from '../core/session';
import { button, login, text } from '../testing';
import { SLIDES, STOPS } from './content';
import { Intro } from './intro';
import { IntroTour } from './intro-tour';
import { Tour } from './tour';

beforeEach(() => localStorage.clear());
afterEach(() => vi.restoreAllMocks());

const key = (target: Element | Document, name: string, options: KeyboardEventInit = {}) =>
  target.dispatchEvent(new KeyboardEvent('keydown', { key: name, bubbles: true, cancelable: true, ...options }));

describe('IntroTour store', () => {
  it('moves from intro to tour to done, separately for each person', () => {
    const store = TestBed.inject(IntroTour);
    expect(store.stage('a')).toBe('intro');
    store.markIntroSeen('a');
    expect(store.stage('a')).toBe('tour');
    store.markTourSeen('a');
    expect(store.stage('a')).toBe('done');
    expect(store.stage('b')).toBe('intro');
  });

  it('is remembered by a new visit, and replay forgets it', () => {
    const first = TestBed.inject(IntroTour);
    first.markIntroSeen('a');
    first.markTourSeen('a');
    expect(new IntroTour().stage('a')).toBe('done');
    first.replay('a');
    expect(first.stage('a')).toBe('intro');
    expect(new IntroTour().stage('a')).toBe('intro');
  });

  it('still remembers for this visit when storage is blocked', () => {
    vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => {
      throw new Error('blocked');
    });
    const store = TestBed.inject(IntroTour);
    store.markIntroSeen('a');
    expect(store.stage('a')).toBe('tour');
  });
});

describe('Intro', () => {
  let fixture: ComponentFixture<Intro>;
  let host: HTMLElement;
  let events: string[];

  beforeEach(async () => {
    fixture = TestBed.createComponent(Intro);
    fixture.componentRef.setInput('slides', SLIDES.OFFICER);
    events = [];
    fixture.componentInstance.tour.subscribe(() => events.push('tour'));
    fixture.componentInstance.skip.subscribe(() => events.push('skip'));
    host = fixture.nativeElement;
    document.body.append(host);
    await fixture.whenStable();
  });
  afterEach(() => host.remove());

  const dialog = () => host.querySelector<HTMLElement>('[role="dialog"]')!;
  const press = async (label: string) => {
    button(host, label).click();
    await fixture.whenStable();
  };

  it('opens as a dialog on the first slide, with focus inside', () => {
    expect(dialog().getAttribute('aria-label')).toBe('Welcome to Promise');
    expect(text(dialog())).toContain('Step 1 of 3');
    expect(text(dialog())).toContain('Every promise, in the open');
    expect(dialog().contains(document.activeElement)).toBe(true);
  });

  it('moves one slide at a time and slides in from the side it moves to', async () => {
    await press('Next');
    expect(text(dialog())).toContain('Work the claim that is due next');
    expect(host.querySelector('.ob-text > div')!.className).toBe('ob-in-next');
    await press('Back');
    expect(text(dialog())).toContain('Step 1 of 3');
    expect(host.querySelector('.ob-text > div')!.className).toBe('ob-in-back');
  });

  it('offers the tour or a way out on the last slide', async () => {
    await press('Next');
    await press('Next');
    expect(text(dialog())).toContain('Suggestions, not orders');
    await press('Take a quick tour');
    await press('Skip the tour');
    expect(events).toEqual(['tour', 'skip']);
  });

  it('closes on Escape', () => {
    key(dialog(), 'Escape');
    expect(events).toEqual(['skip']);
  });

  it('keeps Tab inside the dialog', () => {
    const buttons = [...host.querySelectorAll('button')];
    buttons.at(-1)!.focus();
    key(buttons.at(-1)!, 'Tab');
    expect(document.activeElement).toBe(buttons[0]);
    key(buttons[0]!, 'Tab', { shiftKey: true });
    expect(document.activeElement).toBe(buttons.at(-1));
  });

  it('animates its picture', () => {
    expect(host.querySelector('svg .intro-draw')).not.toBeNull();
  });
});

describe('Tour', () => {
  let fixture: ComponentFixture<Tour>;
  let host: HTMLElement;
  let page: HTMLElement;
  let finished: number;

  /** jsdom has no layout, so marked controls are given a size. */
  async function start(targets: string[]) {
    page = document.createElement('div');
    page.innerHTML = targets.map((t) => `<button data-tour="${t}">${t}</button>`).join('');
    document.body.append(page);
    vi.spyOn(Element.prototype, 'getBoundingClientRect').mockImplementation(function (this: Element) {
      const marked = this.hasAttribute('data-tour');
      return { top: 10, left: 10, width: marked ? 100 : 0, height: marked ? 40 : 0 } as DOMRect;
    });
    fixture = TestBed.createComponent(Tour);
    fixture.componentRef.setInput('stops', STOPS.MANAGER);
    finished = 0;
    fixture.componentInstance.done.subscribe(() => finished++);
    host = fixture.nativeElement;
    document.body.append(host);
    await fixture.whenStable();
  }
  afterEach(() => {
    host.remove();
    page.remove();
  });

  const press = async (label: string) => {
    button(host, label).click();
    await fixture.whenStable();
  };

  it('leaves out a stop whose control is not on screen', async () => {
    await start(['nav-approvals', 'replay']);
    expect(text(host)).toContain('1 of 2');
    expect(text(host)).toContain('Approvals');
    expect(host.querySelector('.ob-spot')).not.toBeNull();
    await press('Next');
    expect(text(host)).toContain('Seen it already?');
    await press('Back');
    expect(text(host)).toContain('1 of 2');
    await press('Next');
    await press('Done');
    expect(finished).toBe(1);
  });

  it('can be left with Skip or Escape', async () => {
    await start(['nav-approvals']);
    await press('Skip tour');
    key(host.querySelector('[role="dialog"]')!, 'Escape');
    expect(finished).toBe(2);
  });

  it('ends at once when there is nothing to point at', async () => {
    await start([]);
    expect(finished).toBe(1);
  });
});

describe('first run in the app', () => {
  let fixture: ComponentFixture<App>;
  let host: HTMLElement;

  async function open() {
    TestBed.configureTestingModule({ providers: [provideRouter([])] });
    fixture = TestBed.createComponent(App);
    host = fixture.nativeElement;
    await fixture.whenStable();
  }

  it('shows nothing before sign-in', async () => {
    await open();
    expect(host.querySelector('[role="dialog"]')).toBeNull();
    expect(host.querySelector('main')!.hasAttribute('inert')).toBe(false);
  });

  it('covers the page for a new person, frees it afterwards, and can be replayed', async () => {
    await open();
    TestBed.inject(Session).start(login('CLAIMANT'));
    await fixture.whenStable();
    expect(host.querySelector('main')!.hasAttribute('inert')).toBe(true);
    expect(host.querySelector('header')!.hasAttribute('inert')).toBe(true);
    expect(text(host)).toContain('Step 1 of 3');

    button(host.querySelector('[role="dialog"]')!, 'Skip').click();
    await fixture.whenStable();
    expect(host.querySelector('[role="dialog"]')).toBeNull();
    expect(host.querySelector('main')!.hasAttribute('inert')).toBe(false);

    button(host, 'Show the intro again').click();
    await fixture.whenStable();
    expect(text(host)).toContain('Step 1 of 3');
  });

  it('does not show again to the same person after signing in again', async () => {
    await open();
    const session = TestBed.inject(Session);
    session.start(login('OFFICER'));
    await fixture.whenStable();
    button(host.querySelector('[role="dialog"]')!, 'Skip').click();
    session.end();
    await fixture.whenStable();
    session.start(login('OFFICER'));
    await fixture.whenStable();
    expect(host.querySelector('[role="dialog"]')).toBeNull();
  });
});
