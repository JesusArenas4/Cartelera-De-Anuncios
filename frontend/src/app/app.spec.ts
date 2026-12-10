import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { App } from './app';
import { routes } from './app.routes';
import { AuthStore } from './core/auth/auth.store';
import { KeycloakDePrueba, proveerKeycloak } from './core/auth/sesion-de-prueba';
import { CarteleraPage } from './features/cartelera/cartelera.page';
import { ModeracionPage } from './features/moderacion/moderacion.page';
import { ReglasPage } from './features/moderacion/reglas.page';

describe('App', () => {
  async function iniciarComo(keycloak: KeycloakDePrueba): Promise<HTMLElement> {
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [
        proveerKeycloak(keycloak),
        provideRouter(routes),
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    }).compileComponents();
    await TestBed.inject(AuthStore).iniciar();
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  function enlaces(host: HTMLElement): (string | undefined)[] {
    return Array.from(host.querySelectorAll('nav a')).map((a) => a.textContent?.trim());
  }

  it('el autor ve la cartelera, su nombre y el botón de cerrar sesión, pero no moderación', async () => {
    const host = await iniciarComo(new KeycloakDePrueba({ sub: 'a-1', nombre: 'autor1', roles: ['autor'] }));

    expect(enlaces(host)).toEqual(['Cartelera']);
    expect(host.querySelector('.sesion')?.textContent).toContain('autor1');
    expect(host.querySelector('.sesion button')?.textContent).toContain('Cerrar sesión');
  });

  it('el moderador ve los enlaces a cartelera y moderación', async () => {
    const host = await iniciarComo(new KeycloakDePrueba({ sub: 'm-1', nombre: 'moderador1', roles: ['moderador'] }));

    expect(enlaces(host)).toEqual(['Cartelera', 'Moderación']);
  });

  it('cerrar sesión le pide a Keycloak que termine la sesión', async () => {
    const keycloak = new KeycloakDePrueba({ sub: 'a-1', roles: ['autor'] });
    const host = await iniciarComo(keycloak);

    host.querySelector<HTMLButtonElement>('.sesion button')!.click();
    await Promise.resolve();

    expect(keycloak.cierres).toHaveLength(1);
  });

  it('si Keycloak no responde muestra un aviso y nada más', async () => {
    const keycloak = new KeycloakDePrueba({ sub: 'a-1', roles: ['autor'] });
    keycloak.falloAlIniciar = true;
    const host = await iniciarComo(keycloak);

    expect(host.querySelector('[role="alert"]')?.textContent).toContain('inicio de sesión');
    expect(host.querySelector('nav')).toBeNull();
    expect(host.querySelector('router-outlet')).toBeNull();
  });

  it('carga bajo demanda la página de cada ruta', async () => {
    await iniciarComo(new KeycloakDePrueba({ sub: 'm-1', roles: ['moderador'] }));
    const router = TestBed.inject(Router);
    const cartelera = routes.find((r) => r.path === 'cartelera');
    const moderacion = routes.find((r) => r.path === 'moderacion');

    expect(await cartelera?.loadComponent?.()).toBe(CarteleraPage);
    expect(await moderacion?.loadComponent?.()).toBe(ModeracionPage);
    expect(await router.navigateByUrl('/moderacion')).toBe(true);

    const reglas = routes.find((r) => r.path === 'moderacion/reglas');
    expect(await reglas?.loadComponent?.()).toBe(ReglasPage);
    expect(reglas?.canActivate).toEqual(moderacion?.canActivate);
  });
});
