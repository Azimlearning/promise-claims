import { Component, input } from '@angular/core';
import { Picture } from './content';

/** Small drawings for the slides. pathLength="1" lets one CSS rule draw any line, whatever its length. */
@Component({
  selector: 'app-intro-picture',
  template: `
    <svg viewBox="0 0 160 120" aria-hidden="true" focusable="false">
      @switch (kind()) {
        @case ('promises') {
          <path class="line intro-draw" pathLength="1" d="M22 60 H138" />
          <g class="intro-pop" style="animation-delay: .35s"><circle class="dot done" cx="32" cy="60" r="14" /><path class="tick" d="M25 60 l5 5 l9 -10" /></g>
          <g class="intro-pop" style="animation-delay: .65s"><circle class="dot done" cx="80" cy="60" r="14" /><path class="tick" d="M73 60 l5 5 l9 -10" /></g>
          <g class="intro-pop" style="animation-delay: .95s"><circle class="dot due" cx="128" cy="60" r="14" /><path class="tick" d="M128 52 v9 l6 4" /></g>
        }
        @case ('work') {
          <rect class="sheet intro-rise" x="40" y="16" width="80" height="88" rx="8" />
          <path class="line intro-draw" pathLength="1" style="animation-delay: .25s" d="M54 40 H106" />
          <path class="line intro-draw" pathLength="1" style="animation-delay: .5s" d="M54 58 H106" />
          <path class="line intro-draw" pathLength="1" style="animation-delay: .75s" d="M54 76 H90" />
          <g class="intro-pop" style="animation-delay: 1.1s"><circle class="dot done" cx="116" cy="94" r="14" /><path class="tick" d="M109 94 l5 5 l9 -10" /></g>
        }
        @default {
          <path class="line intro-draw" pathLength="1" d="M80 14 L122 30 V62 C122 86 103 100 80 108 C57 100 38 86 38 62 V30 Z" />
          <path class="line intro-draw" pathLength="1" style="animation-delay: .8s" d="M62 62 l13 13 l24 -26" />
        }
      }
    </svg>
  `,
})
export class IntroPicture {
  readonly kind = input.required<Picture>();
}
