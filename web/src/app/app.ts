import { Component, computed, ElementRef, inject, viewChild } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NavigationEnd, NavigationStart, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { Role } from './core/api-types';
import { Notices } from './core/notices';
import { Session } from './core/session';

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
  imports: [RouterLink, RouterLinkActive, RouterOutlet],
  template: `
    <button type="button" class="skip" (click)="focusContent()">Skip to content</button>
    <header class="bar">
      <strong>Promise</strong>
      @if (session.user(); as user) {
        <nav aria-label="Main">
          @for (link of menu(); track link.path) {
            <a [routerLink]="link.path" routerLinkActive ariaCurrentWhenActive="page">{{ link.text }}</a>
          }
        </nav>
        <div class="who">
          <span>{{ user.displayName }}</span>
          <button type="button" class="quiet" (click)="signOut()">Sign out</button>
        </div>
      }
    </header>
    <main #content tabindex="-1">
      <p class="notice" role="status" aria-live="polite">{{ notices.text() }}</p>
      <router-outlet />
    </main>
  `,
})
export class App {
  protected readonly session = inject(Session);
  protected readonly notices = inject(Notices);
  protected readonly menu = computed(() => {
    const user = this.session.user();
    return user ? MENU[user.role] : [];
  });

  private readonly router = inject(Router);
  private readonly content = viewChild.required<ElementRef<HTMLElement>>('content');
  private firstPage = true;

  constructor() {
    this.router.events.pipe(takeUntilDestroyed()).subscribe((event) => {
      if (event instanceof NavigationStart) {
        this.notices.clear();
      }
      if (event instanceof NavigationEnd) {
        // A new page was opened without a page load, so keyboard and screen reader users are moved to it.
        if (!this.firstPage) {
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
