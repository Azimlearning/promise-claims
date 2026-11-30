import { inject } from '@angular/core';
import { Routes } from '@angular/router';
import { homeFor, roleGuard } from './core/guards';
import { Session } from './core/session';

/** Each screen is loaded only when it is opened. */
export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: () => homeFor(inject(Session).user()?.role) },
  { path: 'sign-in', title: 'Sign in', loadComponent: () => import('./sign-in/sign-in').then((m) => m.SignIn) },
  {
    path: 'claims',
    canActivate: [roleGuard('CLAIMANT')],
    children: [
      { path: '', title: 'My claims', loadComponent: () => import('./claimant/my-claims').then((m) => m.MyClaims) },
      { path: 'new', title: 'Report a claim', loadComponent: () => import('./claimant/report-claim').then((m) => m.ReportClaimPage) },
      { path: ':claimId', title: 'Claim', loadComponent: () => import('./claimant/claim-page').then((m) => m.ClaimPageComponent) },
    ],
  },
  {
    path: 'queue',
    canActivate: [roleGuard('OFFICER')],
    children: [
      { path: '', title: 'Queue', loadComponent: () => import('./officer/queue').then((m) => m.Queue) },
      { path: ':claimId', title: 'Claim workspace', loadComponent: () => import('./officer/workspace').then((m) => m.Workspace) },
    ],
  },
  {
    path: 'approvals',
    title: 'Approvals',
    canActivate: [roleGuard('MANAGER')],
    loadComponent: () => import('./manager/approvals').then((m) => m.Approvals),
  },
  {
    path: 'figures',
    title: 'Figures',
    canActivate: [roleGuard('MANAGER')],
    loadComponent: () => import('./manager/figures').then((m) => m.Figures),
  },
  {
    path: 'market-claims',
    canActivate: [roleGuard('MANAGER')],
    children: [
      { path: '', title: 'Claims', loadComponent: () => import('./manager/market-claims').then((m) => m.MarketClaims) },
      { path: ':claimId', title: 'Claim', loadComponent: () => import('./manager/manager-claim').then((m) => m.ManagerClaim) },
    ],
  },
  { path: '**', redirectTo: '' },
];
