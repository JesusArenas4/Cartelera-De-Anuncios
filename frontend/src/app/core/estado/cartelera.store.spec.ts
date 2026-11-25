import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { problemDetailInterceptor } from '../api/problem-detail.interceptor';
import { CarteleraStore } from './cartelera.store';

describe('CarteleraStore', () => {
  let store: CarteleraStore;
  let backend: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([problemDetailInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    store = TestBed.inject(CarteleraStore);
    backend = TestBed.inject(HttpTestingController);
  });

  afterEach(() => backend.verify());

  it('empieza vacía y sin cargar', () => {
    expect(store.total()).toBe(0);
    expect(store.cargando()).toBe(false);
    expect(store.vacia()).toBe(true);
  });

  it('guarda lo que responde publicaciones-service y recalcula el total', () => {
    store.cargar();
    expect(store.cargando()).toBe(true);
    expect(store.vacia()).toBe(false);

    backend.expectOne('/api/publicaciones').flush([
      { id: 'p-1', titulo: 'Vendo bicicleta', autorId: 'a-1', publicadaEn: '2026-11-23T10:00:00Z' },
      {
        id: 'p-2',
        titulo: 'Clases de guitarra',
        autorId: 'a-2',
        publicadaEn: '2026-11-23T11:00:00Z',
      },
    ]);

    expect(store.cargando()).toBe(false);
    expect(store.total()).toBe(2);
    expect(store.publicaciones().map((p) => p.id)).toEqual(['p-1', 'p-2']);
    expect(store.error()).toBeNull();
  });

  it('guarda el ProblemDetail si la carga falla', () => {
    store.cargar();
    backend
      .expectOne('/api/publicaciones')
      .flush(
        { title: 'Servicio no disponible', status: 503 },
        { status: 503, statusText: 'Service Unavailable' },
      );

    expect(store.cargando()).toBe(false);
    expect(store.error()?.title).toBe('Servicio no disponible');
    expect(store.vacia()).toBe(false);
  });
});
