import { afterRenderEffect, Component, computed, ElementRef, input, output, signal, viewChild } from '@angular/core';
import { Slide } from './content';
import { IntroPicture } from './intro-picture';
import { loopFocus } from './loop-focus';

/** The welcome slides, shown once. */
@Component({
  selector: 'app-intro',
  imports: [IntroPicture],
  template: `
    <div class="ob-backdrop">
      <div #panel class="ob-card" role="dialog" aria-modal="true" aria-label="Welcome to Promise" tabindex="-1" (keydown)="keys($event)">
        <div class="ob-picture">
          @for (s of [slide()]; track s.title) {
            <div [class]="'ob-in-' + direction()"><app-intro-picture class="ob-float" [kind]="s.picture" /></div>
          }
        </div>
        <div class="ob-words">
          <div class="ob-top">
            <div class="ob-steps" aria-hidden="true">
              @for (s of slides(); track s.title; let i = $index) {
                <span [class.on]="i <= index()"></span>
              }
            </div>
            <button type="button" class="quiet" (click)="skip.emit()">Skip</button>
          </div>
          <div class="ob-text">
            @for (s of [slide()]; track s.title) {
              <div [class]="'ob-in-' + direction()">
                <p class="muted">Step {{ index() + 1 }} of {{ slides().length }}</p>
                <h2>{{ s.title }}</h2>
                <p>{{ s.text }}</p>
              </div>
            }
          </div>
          <div class="ob-buttons">
            @if (index() > 0) {
              <button type="button" class="quiet" (click)="go(index() - 1)">Back</button>
            }
            @if (last()) {
              <button type="button" class="quiet" (click)="skip.emit()">Skip the tour</button>
              <button type="button" (click)="tour.emit()">Take a quick tour</button>
            } @else {
              <button type="button" (click)="go(index() + 1)">Next</button>
            }
          </div>
        </div>
      </div>
    </div>
  `,
})
export class Intro {
  readonly slides = input.required<Slide[]>();
  /** The person wants the tour next. */
  readonly tour = output<void>();
  /** The person wants neither. */
  readonly skip = output<void>();

  protected readonly index = signal(0);
  protected readonly direction = signal<'next' | 'back'>('next');
  protected readonly slide = computed(() => this.slides()[this.index()] as Slide);
  protected readonly last = computed(() => this.index() === this.slides().length - 1);
  private readonly panel = viewChild.required<ElementRef<HTMLElement>>('panel');

  constructor() {
    // Focus the dialog when it opens and on every slide, so a screen reader reads the new words.
    afterRenderEffect(() => {
      this.index();
      this.panel().nativeElement.focus();
    });
  }

  protected go(to: number): void {
    this.direction.set(to > this.index() ? 'next' : 'back');
    this.index.set(to);
  }

  protected keys(event: KeyboardEvent): void {
    if (event.key === 'Escape') {
      this.skip.emit();
    } else if (event.key === 'Tab') {
      loopFocus(event, this.panel().nativeElement);
    }
  }
}
