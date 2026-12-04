import { TestBed } from '@angular/core/testing';
import { AuthStore, SesionExpiradaError } from './auth.store';
import { KeycloakDePrueba, proveerKeycloak } from './sesion-de-prueba';

describe('AuthStore', () => {
  function crear(keycloak: KeycloakDePrueba): AuthStore {
    TestBed.configureTestingModule({ providers: [proveerKeycloak(keycloak)] });
    return TestBed.inject(AuthStore);
  }

  it('inicia con login obligatorio, PKCE S256 y sin iframe de sesión', async () => {
    const keycloak = new KeycloakDePrueba({ sub: 'a-1', roles: ['autor'] });
    await crear(keycloak).iniciar();

    expect(keycloak.opcionesDeInicio[0]).toEqual({
      onLoad: 'login-required',
      pkceMethod: 'S256',
      checkLoginIframe: false,
    });
  });

  it('lee el usuario del token: el sub como id y solo los roles de la aplicación', async () => {
    const auth = crear(
      new KeycloakDePrueba({
        sub: '1bc6c513-a64f',
        nombre: 'autor1',
        roles: ['default-roles-cartelera', 'offline_access', 'autor'],
      }),
    );
    await auth.iniciar();

    expect(auth.usuario()).toEqual({ id: '1bc6c513-a64f', nombre: 'autor1', roles: ['autor'] });
    expect(auth.autenticado()).toBe(true);
    expect(auth.esAutor()).toBe(true);
    expect(auth.esModerador()).toBe(false);
    expect(auth.inicio()).toBe('/cartelera');
  });

  it('el moderador llega a su escritorio', async () => {
    const auth = crear(new KeycloakDePrueba({ sub: 'm-1', roles: ['moderador'] }));
    await auth.iniciar();

    expect(auth.esModerador()).toBe(true);
    expect(auth.esAutor()).toBe(false);
    expect(auth.inicio()).toBe('/moderacion');
  });

  it('sin nombre en el token usa el sub', async () => {
    const auth = crear(new KeycloakDePrueba({ sub: 'solo-sub', roles: ['autor'] }));
    await auth.iniciar();

    expect(auth.usuario()?.nombre).toBe('solo-sub');
  });

  it('si Keycloak no responde avisa en vez de quedarse en blanco', async () => {
    const keycloak = new KeycloakDePrueba({ sub: 'a-1', roles: ['autor'] });
    keycloak.falloAlIniciar = true;
    const auth = crear(keycloak);
    await auth.iniciar();

    expect(auth.errorDeConexion()).toBe(true);
    expect(auth.autenticado()).toBe(false);
  });

  it('pide renovar el token si vence en menos de 30 s antes de entregarlo', async () => {
    const keycloak = new KeycloakDePrueba({ sub: 'a-1', roles: ['autor'], token: 'abc' });
    const auth = crear(keycloak);
    await auth.iniciar();

    expect(await auth.token()).toBe('abc');
    expect(keycloak.renovaciones).toEqual([30]);
  });

  it('si ya no se puede renovar, manda a iniciar sesión de nuevo', async () => {
    const keycloak = new KeycloakDePrueba({ sub: 'a-1', roles: ['autor'] });
    const auth = crear(keycloak);
    await auth.iniciar();
    keycloak.falloAlRenovar = true;

    await expect(auth.token()).rejects.toBeInstanceOf(SesionExpiradaError);
    expect(keycloak.inicios).toHaveLength(1);
    expect(auth.autenticado()).toBe(false);
  });

  it('al expirar el token lo renueva solo', async () => {
    const keycloak = new KeycloakDePrueba({ sub: 'a-1', roles: ['autor'] });
    await crear(keycloak).iniciar();

    keycloak.onTokenExpired?.();
    await Promise.resolve();

    expect(keycloak.renovaciones).toEqual([30]);
  });

  it('cerrar sesión borra el usuario y vuelve al inicio de la aplicación', async () => {
    const keycloak = new KeycloakDePrueba({ sub: 'a-1', roles: ['autor'] });
    const auth = crear(keycloak);
    await auth.iniciar();

    await auth.cerrarSesion();

    expect(auth.usuario()).toBeNull();
    expect(keycloak.cierres).toEqual([{ redirectUri: window.location.origin }]);
  });
});
