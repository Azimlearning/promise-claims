import { Injectable, signal } from '@angular/core';

export type Stage = 'intro' | 'tour' | 'done';

const INTRO = 'promise.intro.seen';
const TOUR = 'promise.tour.seen';

/**
 * Remembers, per user and per browser, who has seen the intro and the tour. Only a "seen" flag is stored.
 * Storage can fail (private window, blocked), so every mark is also kept in memory for this visit.
 */
@Injectable({ providedIn: 'root' })
export class IntroTour {
  private readonly memory = new Set<string>();
  /** Bumped on every change, so anything that read a stage reads it again. */
  private readonly changes = signal(0);

  stage(userId: string): Stage {
    this.changes();
    if (!this.seen(INTRO, userId)) {
      return 'intro';
    }
    return this.seen(TOUR, userId) ? 'done' : 'tour';
  }

  markIntroSeen(userId: string): void {
    this.mark(INTRO, userId);
  }

  markTourSeen(userId: string): void {
    this.mark(TOUR, userId);
  }

  replay(userId: string): void {
    for (const base of [INTRO, TOUR]) {
      const key = `${base}.${userId}`;
      this.memory.delete(key);
      try {
        localStorage.removeItem(key);
      } catch {
        // Nothing could be stored, so there is nothing to remove.
      }
    }
    this.changes.update((n) => n + 1);
  }

  private seen(base: string, userId: string): boolean {
    const key = `${base}.${userId}`;
    if (this.memory.has(key)) {
      return true;
    }
    try {
      return localStorage.getItem(key) === '1';
    } catch {
      return false;
    }
  }

  private mark(base: string, userId: string): void {
    const key = `${base}.${userId}`;
    this.memory.add(key);
    try {
      localStorage.setItem(key, '1');
    } catch {
      // The memory mark covers this visit.
    }
    this.changes.update((n) => n + 1);
  }
}
