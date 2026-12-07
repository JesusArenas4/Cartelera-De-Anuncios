import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import { problemDetailInterceptor } from '../api/problem-detail.interceptor';
import { authInterceptor } from './auth.interceptor';
import { AuthStore } from './auth.store';
import { KeycloakDePrueba, proveerKeycloak } from './sesion-de-prueba';

describe('authInterceptor', () => {
  let http: HttpClient;
  let backend: HttpTestingController;
  let auth: AuthStore;
  let keycloak: KeycloakDePrueba;

  beforeEach(async () => {
    keycloak = new KeycloakDePrueba({ sub: 'a-1', roles: ['autor'], token: 'token-del-autor' });
    TestBed.configureTestingModule({
      providers: [
        proveerKeycloak(keycloak),
        provideHttpClient(withInterceptors([authInterceptor, problemDetailInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpClient);
    backend = TestBed.inject(HttpTestingController);
    auth = TestBed.inject(AuthStore);
    await auth.iniciar();
  });

  afterEach(() => backend.verify());

  /** El token se pide de forma asíncrona: hay que dejar correr la promesa antes de buscar la petición. */
  async function pendiente(url: string) {
    await new Promise((resolver) => setTimeout(resolver));
    return backend.expectOne(url);
  }

  it('agrega el token a las llamadas a los servicios', async () => {
    const respuesta = firstValueFrom(http.get('/api/publicaciones'));
    const req = await pendiente('/api/publicaciones');

    expect(req.request.headers.get('Authorization')).toBe('Bearer token-del-autor');
    req.flush([]);
    await respuesta;
  });

  it('no manda el token a otras direcciones', async () => {
    const respuesta = firstValueFrom(http.get('http://localhost:8180/realms/cartelera'));
    const req = backend.expectOne('http://localhost:8180/realms/cartelera');

    expect(req.request.headers.has('Authorization')).toBe(false);
    req.flush({});
    await respuesta;
    expect(keycloak.renovaciones).toEqual([]);
  });

  it('un 401 del servicio marca la sesión como rechazada sin entrar en un ciclo de login', async () => {
    const respuesta = firstValueFrom(http.get('/api/publicaciones'));
    (await pendiente('/api/publicaciones')).flush(
      { title: 'Unauthorized', status: 401, detail: 'Se requiere un token válido.' },
      { status: 401, statusText: 'Unauthorized' },
    );

    await expect(respuesta).rejects.toMatchObject({ status: 401 });
    expect(auth.sesionRechazada()).toBe(true);
    expect(keycloak.inicios).toEqual([]);
  });

  it('un 403 no toca la sesión', async () => {
    const respuesta = firstValueFrom(http.post('/api/publicaciones', {}));
    (await pendiente('/api/publicaciones')).flush(
      { title: 'Forbidden', status: 403 },
      { status: 403, statusText: 'Forbidden' },
    );

    await expect(respuesta).rejects.toMatchObject({ status: 403 });
    expect(auth.sesionRechazada()).toBe(false);
  });

  it('si la sesión de Keycloak terminó no llama al servicio y manda a iniciar sesión', async () => {
    keycloak.falloAlRenovar = true;

    await expect(firstValueFrom(http.get('/api/publicaciones'))).rejects.toThrow('La sesión expiró');
    backend.expectNone('/api/publicaciones');
    expect(keycloak.inicios).toHaveLength(1);
  });
});
