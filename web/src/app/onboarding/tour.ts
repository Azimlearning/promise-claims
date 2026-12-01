import { afterNextRender, afterRenderEffect, Component, computed, DestroyRef, ElementRef, inject, input, output, signal, viewChild } from '@angular/core';
import { TourStop } from './content';
import { loopFocus } from './loop-focus';

interface Box {
  top: number;
  left: number;
  width: number;
  height: number;
}

const GAP = 12;
const EDGE = 16;
const BUBBLE_WIDTH = 320;
/** Room needed under a control before the bubble is put above it instead. */
const BUBBLE_ROOM = 200;
const PADDING = 6;

/** The control on screen with this data-tour name, or null. */
function find(target: string): HTMLElement | null {
  for (const el of document.querySelectorAll<HTMLElement>(`[data-tour="${target}"]`)) {
    const box = el.getBoundingClientRect();
    if (box.width > 0 && box.height > 0) {
      return el;
    }
  }
  return null;
}

/** Dims the page and lights one real control at a time. A stop whose control is not on screen is left out. */
@Component({
  selector: 'app-tour',
  template: `
    @if (stop(); as s) {
      <div class="ob-block"></div>
      @if (box(); as b) {
        <div class="ob-spot" [style.top.px]="b.top - padding" [style.left.px]="b.left - padding"
             [style.width.px]="b.width + padding * 2" [style.height.px]="b.height + padding * 2"></div>
        <div #bubble class="ob-bubble" role="dialog" aria-modal="true" [attr.aria-label]="s.title" aria-describedby="ob-tour-text"
             [style.left.px]="place().left" [style.top.px]="place().top" [style.bottom.px]="place().bottom" (keydown)="keys($event)">
          <p class="muted">{{ position() + 1 }} of {{ visible().length }}</p>
          <h2>{{ s.title }}</h2>
          <p id="ob-tour-text">{{ s.text }}</p>
          <div class="ob-buttons">
            <button type="button" class="quiet" (click)="done.emit()">Skip tour</button>
            @if (position() > 0) {
              <button type="button" class="quiet" (click)="move(-1)">Back</button>
            }
            <button #forward type="button" (click)="move(1)">{{ position() === visible().length - 1 ? 'Done' : 'Next' }}</button>
          </div>
        </div>
      }
    }
  `,
})
export class Tour {
  readonly stops = input.required<TourStop[]>();
  readonly done = output<void>();
  protected readonly padding = PADDING;

  /** Stops whose control is on screen now. The page may still be loading, so this is looked up again on every change. */
  protected readonly visible = signal<TourStop[]>([]);
  private readonly current = signal<string | null>(null);
  protected readonly position = computed(() => Math.max(0, this.visible().findIndex((s) => s.target === this.current())));
  protected readonly stop = computed(() => this.visible()[this.position()]);
  protected readonly box = signal<Box | null>(null, {
    equal: (a, b) => a?.top === b?.top && a?.left === b?.left && a?.width === b?.width && a?.height === b?.height,
  });
  protected readonly place = computed(() => {
    const b = this.box();
    if (!b) {
      return { left: EDGE, top: EDGE, bottom: null };
    }
    const width = Math.min(BUBBLE_WIDTH, window.innerWidth - EDGE * 2);
    const left = Math.max(EDGE, Math.min(b.left, window.innerWidth - width - EDGE));
    const below = b.top + b.height + BUBBLE_ROOM <= window.innerHeight;
    return below
      ? { left, top: b.top + b.height + GAP + PADDING, bottom: null }
      : { left, top: null, bottom: window.innerHeight - b.top + GAP + PADDING };
  });

  private readonly forward = viewChild<ElementRef<HTMLButtonElement>>('forward');
  private readonly bubble = viewChild<ElementRef<HTMLElement>>('bubble');

  constructor() {
    const destroy = inject(DestroyRef);
    afterNextRender(() => {
      this.refresh();
      if (!this.visible().length) {
        this.done.emit();
        return;
      }
      const update = () => this.refresh();
      window.addEventListener('resize', update);
      window.addEventListener('scroll', update, true);
      // jsdom has no ResizeObserver.
      const watcher = typeof ResizeObserver === 'undefined' ? null : new ResizeObserver(update);
      watcher?.observe(document.body);
      destroy.onDestroy(() => {
        window.removeEventListener('resize', update);
        window.removeEventListener('scroll', update, true);
        watcher?.disconnect();
      });
    });
    // On each new stop, bring its control into view and put focus on the forward button.
    afterRenderEffect(() => {
      const target = this.stop()?.target;
      if (target) {
        find(target)?.scrollIntoView?.({ block: 'nearest' });
        this.forward()?.nativeElement.focus();
      }
    });
  }

  protected move(step: 1 | -1): void {
    const next = this.visible()[this.position() + step];
    if (!next) {
      this.done.emit();
      return;
    }
    this.current.set(next.target);
    this.refresh();
  }

  protected keys(event: KeyboardEvent): void {
    const bubble = this.bubble()?.nativeElement;
    if (event.key === 'Escape') {
      this.done.emit();
    } else if (event.key === 'Tab' && bubble) {
      loopFocus(event, bubble);
    }
  }

  private refresh(): void {
    this.visible.set(this.stops().filter((s) => find(s.target)));
    const stop = this.stop();
    if (!stop) {
      this.box.set(null);
      return;
    }
    this.current.set(stop.target);
    const r = find(stop.target)!.getBoundingClientRect();
    this.box.set({ top: r.top, left: r.left, width: r.width, height: r.height });
  }
}
