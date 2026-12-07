import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { CasoPendiente, ColaCasos } from '../api/moderacion.api';
import { problemDetailInterceptor } from '../api/problem-detail.interceptor';
import { ColaModeracionStore, INTERVALO_SONDEO_MS } from './cola-moderacion.store';

function caso(id: number): CasoPendiente {
  return {
    id,
    publicacionId: 100 + id,
    autorId: 'autor-1',
    texto: 'Título\nCuerpo',
    creadoEn: '2026-12-07T08:00:00Z',
    cantidadReportes: 1,
    reportes: [{ motivo: 'Es spam', reportadoEn: '2026-12-07T08:00:00Z' }],
    evidencias: [],
  };
}

function cola(casos: CasoPendiente[], extra: Partial<ColaCasos> = {}): ColaCasos {
  return {
    elementos: casos,
    pagina: 0,
    tamano: 20,
    totalPendientes: casos.length,
    hayMas: false,
    ...extra,
  };
}

describe('ColaModeracionStore', () => {
  let store: ColaModeracionStore;
  let backend: HttpTestingController;

  beforeEach(() => {
    vi.useFakeTimers();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([problemDetailInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    store = TestBed.inject(ColaModeracionStore);
    backend = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    store.detenerSondeo();
    backend.verify();
    vi.useRealTimers();
  });

  function responder(respuesta: ColaCasos, url = '/api/moderacion/casos?pagina=0'): void {
    backend.expectOne(url).flush(respuesta);
  }

  it('carga la cola al iniciar y guarda el total de pendientes', () => {
    store.iniciarSondeo();
    vi.advanceTimersByTime(0);
    expect(store.cargando()).toBe(true);

    responder(cola([caso(1), caso(2)]));

    expect(store.casos().map((c) => c.id)).toEqual([1, 2]);
    expect(store.totalPendientes()).toBe(2);
    expect(store.cargando()).toBe(false);
  });

  it('el contador refleja un caso nuevo en la siguiente consulta, sin recargar', () => {
    store.iniciarSondeo();
    vi.advanceTimersByTime(0);
    responder(cola([caso(1)]));
    expect(store.totalPendientes()).toBe(1);

    vi.advanceTimersByTime(INTERVALO_SONDEO_MS);
    responder(cola([caso(1), caso(2)]));

    expect(store.totalPendientes()).toBe(2);
    expect(store.casos()).toHaveLength(2);
  });

  it('un error se muestra y el sondeo sigue intentando', () => {
    store.iniciarSondeo();
    vi.advanceTimersByTime(0);
    backend
      .expectOne('/api/moderacion/casos?pagina=0')
      .flush(
        {
          title: 'Forbidden',
          status: 403,
          detail: 'No tiene permiso para realizar esta operación.',
        },
        { status: 403, statusText: 'Forbidden' },
      );
    expect(store.error()?.status).toBe(403);

    vi.advanceTimersByTime(INTERVALO_SONDEO_MS);
    responder(cola([caso(1)]));

    expect(store.error()).toBeNull();
    expect(store.totalPendientes()).toBe(1);
  });

  it('al detener el sondeo no vuelve a consultar', () => {
    store.iniciarSondeo();
    vi.advanceTimersByTime(0);
    responder(cola([]));

    store.detenerSondeo();
    vi.advanceTimersByTime(INTERVALO_SONDEO_MS * 3);

    backend.expectNone('/api/moderacion/casos?pagina=0');
  });

  it('pasa a la página siguiente y vuelve a la anterior', () => {
    store.iniciarSondeo();
    vi.advanceTimersByTime(0);
    responder(cola([caso(1)], { totalPendientes: 30, hayMas: true }));
    expect(store.hayAnterior()).toBe(false);

    store.siguiente();
    vi.advanceTimersByTime(0);
    responder(
      cola([caso(21)], { pagina: 1, totalPendientes: 30 }),
      '/api/moderacion/casos?pagina=1',
    );
    expect(store.pagina()).toBe(1);
    expect(store.hayAnterior()).toBe(true);

    store.anterior();
    vi.advanceTimersByTime(0);
    responder(cola([caso(1)], { totalPendientes: 30, hayMas: true }));
    expect(store.pagina()).toBe(0);
  });
});
