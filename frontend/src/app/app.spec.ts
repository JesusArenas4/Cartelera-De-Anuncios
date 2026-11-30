import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { App } from './app';
import { routes } from './app.routes';
import { CarteleraPage } from './features/cartelera/cartelera.page';
import { ModeracionPage } from './features/moderacion/moderacion.page';

describe('App', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [provideRouter(routes), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
  });

  it('muestra los enlaces a cartelera y moderación', async () => {
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    const enlaces = Array.from(
      (fixture.nativeElement as HTMLElement).querySelectorAll('nav a'),
    ).map((a) => a.textContent?.trim());

    expect(enlaces).toEqual(['Cartelera', 'Moderación']);
  });

  it('carga bajo demanda la página de cada ruta', async () => {
    const router = TestBed.inject(Router);
    const cartelera = routes.find((r) => r.path === 'cartelera');
    const moderacion = routes.find((r) => r.path === 'moderacion');

    expect(await cartelera?.loadComponent?.()).toBe(CarteleraPage);
    expect(await moderacion?.loadComponent?.()).toBe(ModeracionPage);
    expect(await router.navigateByUrl('/moderacion')).toBe(true);
  });
});
