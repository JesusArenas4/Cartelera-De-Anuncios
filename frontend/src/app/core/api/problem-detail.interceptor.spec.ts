import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import { problemDetailInterceptor } from './problem-detail.interceptor';
import { ErrorApi } from './problema-api';

describe('problemDetailInterceptor', () => {
  let http: HttpClient;
  let backend: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([problemDetailInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpClient);
    backend = TestBed.inject(HttpTestingController);
  });

  afterEach(() => backend.verify());

  async function fallaCon(flush: (url: string) => void): Promise<ErrorApi> {
    const respuesta = firstValueFrom(http.get('/api/publicaciones'));
    flush('/api/publicaciones');
    try {
      await respuesta;
    } catch (error) {
      return error as ErrorApi;
    }
    throw new Error('La petición debía fallar');
  }

  it('entrega el ProblemDetail del backend con sus extensiones', async () => {
    const error = await fallaCon((url) =>
      backend.expectOne(url).flush(
        {
          type: 'https://cartelera/problemas/autor-restringido',
          title: 'Autor restringido',
          status: 403,
          detail: 'Tiene una restricción vigente hasta el 31 de diciembre',
          instance: '/api/publicaciones',
          restriccionFin: '2026-12-31T23:59:59Z',
        },
        { status: 403, statusText: 'Forbidden' },
      ),
    );

    expect(error).toBeInstanceOf(ErrorApi);
    expect(error.status).toBe(403);
    expect(error.problema.title).toBe('Autor restringido');
    expect(error.problema['restriccionFin']).toBe('2026-12-31T23:59:59Z');
    expect(error.message).toBe('Tiene una restricción vigente hasta el 31 de diciembre');
  });

  it('usa el estado HTTP si el ProblemDetail no lo trae', async () => {
    const error = await fallaCon((url) =>
      backend
        .expectOne(url)
        .flush({ title: 'Moderación no disponible' }, { status: 503, statusText: 'Unavailable' }),
    );

    expect(error.status).toBe(503);
    expect(error.problema.title).toBe('Moderación no disponible');
  });

  it('arma un ProblemDetail cuando el cuerpo no lo es', async () => {
    const error = await fallaCon((url) =>
      backend.expectOne(url).flush('<html>Bad Gateway</html>', {
        status: 502,
        statusText: 'Bad Gateway',
      }),
    );

    expect(error.problema).toEqual({ title: 'Bad Gateway', status: 502 });
  });

  it('informa servicio no disponible si no hubo respuesta', async () => {
    const error = await fallaCon((url) =>
      backend.expectOne(url).error(new ProgressEvent('error'), { status: 0 }),
    );

    expect(error.status).toBe(0);
    expect(error.problema.title).toBe('Servicio no disponible');
  });
});
