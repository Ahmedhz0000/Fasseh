import { ApplicationConfig } from '@angular/core';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import { provideAnimations } from '@angular/platform-browser/animations';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { routes } from './app.routes';
import { jwtInterceptor } from './interceptors/jwt.interceptor';

/**
 * Global Application Configuration.
 * 
 * In Angular 17 standalone applications, app.config.ts acts as the provider engine,
 * replacing the old @NgModule imports.
 * 
 * - provideRouter: sets up application routing with optional route param binding to inputs.
 * - provideAnimations: enables the Angular animation builder system for fluid page transitions.
 * - provideHttpClient: injects the HTTP request framework for client-server interaction.
 */
export const appConfig: ApplicationConfig = {
  providers: [
    provideRouter(routes, withComponentInputBinding()),
    provideAnimations(),
    provideHttpClient(withInterceptors([jwtInterceptor]))
  ]
};
