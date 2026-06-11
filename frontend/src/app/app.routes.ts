import { Routes } from '@angular/router';

/**
 * Route Configuration.
 * 
 * Standalone routes loaded dynamically or directly.
 * For Phase 1, we point the empty route to the LiveTranscriptionComponent.
 */
import { authGuard } from './guards/auth.guard';

export const routes: Routes = [
  {
    path: 'login',
    loadComponent: () => import('./pages/login/login.component')
      .then(m => m.LoginComponent),
    title: 'Sign In — Fasseh فصيح'
  },
  {
    path: 'register',
    loadComponent: () => import('./pages/register/register.component')
      .then(m => m.RegisterComponent),
    title: 'Create Account — Fasseh فصيح'
  },
  {
    path: '',
    loadComponent: () => import('./pages/live-transcription/live-transcription.component')
      .then(m => m.LiveTranscriptionComponent),
    canActivate: [authGuard],
    title: 'Live Subtitles — Fasseh فصيح'
  },
  {
    path: 'history',
    loadComponent: () => import('./pages/meeting-history/meeting-history.component')
      .then(m => m.MeetingHistoryComponent),
    canActivate: [authGuard],
    title: 'Meeting History — Fasseh فصيح'
  },
  {
    path: 'meetings/:id',
    loadComponent: () => import('./pages/meeting-details/meeting-details.component')
      .then(m => m.MeetingDetailsComponent),
    canActivate: [authGuard],
    title: 'Meeting Intelligence — Fasseh فصيح'
  },
  {
    path: '**',
    redirectTo: ''
  }
];
