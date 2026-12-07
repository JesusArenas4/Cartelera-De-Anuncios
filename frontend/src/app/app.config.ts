import { provideHttpClient, withFetch, withInterceptors } from '@angular/common/http';
import {
  ApplicationConfig,
  inject,
  provideAppInitializer,
  provideBrowserGlobalErrorListeners,
} from '@angular/core';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import { routes } from './app.routes';
import { problemDetailInterceptor } from './core/api/problem-detail.interceptor';
import { authInterceptor } from './core/auth/auth.interceptor';
import { AuthStore } from './core/auth/auth.store';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    // HU-08: nada se muestra sin sesión; sin ella Keycloak redirige a su página de login.
    provideAppInitializer(() => inject(AuthStore).iniciar()),
    provideRouter(routes, withComponentInputBinding()),
    // El orden importa: primero se agrega el token, después se traducen los errores a ProblemDetail.
    provideHttpClient(withFetch(), withInterceptors([authInterceptor, problemDetailInterceptor])),
  ],
};
