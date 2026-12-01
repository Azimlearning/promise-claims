import { Component, computed, inject, input } from '@angular/core';
import { Role } from '../core/api-types';
import { SLIDES, STOPS } from './content';
import { Intro } from './intro';
import { IntroTour } from './intro-tour';
import { Tour } from './tour';

/** Shows the intro, then the tour, to a person who has not seen them. The app shell makes the page behind inert. */
@Component({
  selector: 'app-onboarding',
  imports: [Intro, Tour],
  template: `
    @switch (store.stage(userId())) {
      @case ('intro') {
        <app-intro [slides]="slides()" (tour)="store.markIntroSeen(userId())" (skip)="skipAll()" />
      }
      @case ('tour') {
        <app-tour [stops]="stops()" (done)="store.markTourSeen(userId())" />
      }
    }
  `,
})
export class Onboarding {
  readonly userId = input.required<string>();
  readonly role = input.required<Role>();

  protected readonly store = inject(IntroTour);
  protected readonly slides = computed(() => SLIDES[this.role()]);
  protected readonly stops = computed(() => STOPS[this.role()]);

  protected skipAll(): void {
    this.store.markIntroSeen(this.userId());
    this.store.markTourSeen(this.userId());
  }
}
