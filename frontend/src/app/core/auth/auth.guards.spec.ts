import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { inicioSegunRol, soloModerador } from './auth.guards';
import { AuthStore } from './auth.store';
import { KeycloakDePrueba, proveerKeycloak } from './sesion-de-prueba';

@Component({ template: '' })
class PaginaVacia {}

describe('guards por rol', () => {
  async function navegarComo(roles: string[], url: string): Promise<string> {
    TestBed.configureTestingModule({
      providers: [
        proveerKeycloak(new KeycloakDePrueba({ sub: 'u-1', roles })),
        provideRouter([
          { path: '', pathMatch: 'full', redirectTo: inicioSegunRol },
          { path: 'cartelera', component: PaginaVacia },
          { path: 'moderacion', component: PaginaVacia, canActivate: [soloModerador] },
          { path: '**', redirectTo: inicioSegunRol },
        ]),
      ],
    });
    await TestBed.inject(AuthStore).iniciar();
    const router = TestBed.inject(Router);
    await router.navigateByUrl(url);
    return router.url;
  }

  it('el autor llega a la cartelera', async () => {
    expect(await navegarComo(['autor'], '/')).toBe('/cartelera');
  });

  it('el moderador llega a moderación', async () => {
    expect(await navegarComo(['moderador'], '/')).toBe('/moderacion');
  });

  it('el autor que escribe /moderacion termina en la cartelera', async () => {
    expect(await navegarComo(['autor'], '/moderacion')).toBe('/cartelera');
  });

  it('el moderador entra a moderación y también puede ver la cartelera', async () => {
    expect(await navegarComo(['moderador'], '/moderacion')).toBe('/moderacion');
    expect(await TestBed.inject(Router).navigateByUrl('/cartelera')).toBe(true);
  });

  it('una ruta desconocida lleva al inicio del rol', async () => {
    expect(await navegarComo(['moderador'], '/no-existe')).toBe('/moderacion');
  });

  it('sin roles de la aplicación no entra a moderación', async () => {
    expect(await navegarComo(['offline_access'], '/moderacion')).toBe('/cartelera');
  });
});
