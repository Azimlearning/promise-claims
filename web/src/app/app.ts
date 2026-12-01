import { Component, computed, effect, ElementRef, inject, viewChild } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NavigationEnd, NavigationStart, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { Role } from './core/api-types';
import { Notices } from './core/notices';
import { Session } from './core/session';
import { IntroTour } from './onboarding/intro-tour';
import { Onboarding } from './onboarding/onboarding';

interface MenuLink {
  path: string;
  text: string;
}

const MENU: Record<Role, MenuLink[]> = {
  CLAIMANT: [{ path: '/claims', text: 'My claims' }],
  OFFICER: [{ path: '/queue', text: 'Queue' }],
  MANAGER: [
    { path: '/approvals', text: 'Approvals' },
    { path: '/market-claims', text: 'Claims' },
    { path: '/figures', text: 'Figures' },
  ],
};

@Component({
  selector: 'app-root',
  imports: [Onboarding, RouterLink, RouterLinkActive, RouterOutlet],
  template: `
    <button type="button" class="skip" [attr.inert]="inert()" (click)="focusContent()">Skip to content</button>
    <header class="bar" [attr.inert]="inert()">
      <strong>Promise</strong>
      @if (session.user(); as user) {
        <nav aria-label="Main">
          @for (link of menu(); track link.path) {
            <a [routerLink]="link.path" routerLinkActive ariaCurrentWhenActive="page" [attr.data-tour]="'nav-' + link.path.slice(1)">{{ link.text }}</a>
          }
        </nav>
        <div class="who">
          <span>{{ user.displayName }}</span>
          <button type="button" class="quiet" data-tour="replay" (click)="intro.replay(user.userId)">Show the intro again</button>
          <button type="button" class="quiet" (click)="signOut()">Sign out</button>
        </div>
      }
    </header>
    <main #content tabindex="-1" [attr.inert]="inert()">
      <p class="notice" role="status" aria-live="polite">{{ notices.text() }}</p>
      <router-outlet />
    </main>
    @if (session.user(); as user) {
      <app-onboarding [userId]="user.userId" [role]="user.role" />
    }
  `,
})
export class App {
  protected readonly session = inject(Session);
  protected readonly notices = inject(Notices);
  protected readonly intro = inject(IntroTour);
  /** True while the intro or the tour is showing. */
  private readonly covered = computed(() => {
    const user = this.session.user();
    return !!user && this.intro.stage(user.userId) !== 'done';
  });
  /** Nothing behind the intro or the tour can be focused or clicked. */
  protected readonly inert = computed(() => (this.covered() ? '' : null));
  protected readonly menu = computed(() => {
    const user = this.session.user();
    return user ? MENU[user.role] : [];
  });

  private readonly router = inject(Router);
  private readonly content = viewChild.required<ElementRef<HTMLElement>>('content');
  private firstPage = true;

  constructor() {
    // When the intro or the tour ends, give focus back to the page, once it is no longer inert.
    let wasCovered = false;
    effect(() => {
      const covered = this.covered();
      if (wasCovered && !covered && this.session.user()) {
        setTimeout(() => this.focusContent());
      }
      wasCovered = covered;
    });
    this.router.events.pipe(takeUntilDestroyed()).subscribe((event) => {
      if (event instanceof NavigationStart) {
        this.notices.clear();
      }
      if (event instanceof NavigationEnd) {
        // A new page was opened without a page load, so keyboard and screen reader users are moved to it.
        if (!this.firstPage && !this.covered()) {
          this.focusContent();
        }
        this.firstPage = false;
      }
    });
  }

  protected focusContent(): void {
    this.content().nativeElement.focus();
  }

  protected signOut(): void {
    this.session.end();
    this.router.navigate(['/sign-in']);
  }
}
