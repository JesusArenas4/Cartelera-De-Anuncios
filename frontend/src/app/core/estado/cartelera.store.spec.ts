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

  it('envía los dos filtros sin espacios y omite los vacíos', () => {
    store.filtrar({ categoria: ' Ventas ', autorId: 'a-1' });
    const ambos = backend.expectOne((r) => r.url === '/api/publicaciones');
    expect(ambos.request.params.get('categoria')).toBe('Ventas');
    expect(ambos.request.params.get('autorId')).toBe('a-1');
    ambos.flush([]);
    expect(store.vacia()).toBe(true);

    store.filtrar({ categoria: '  ', autorId: '' });
    const ninguno = backend.expectOne('/api/publicaciones');
    expect(ninguno.request.params.keys()).toEqual([]);
    ninguno.flush([]);
  });

  it('cancela la petición anterior al cambiar de filtro', () => {
    store.filtrar({ categoria: 'Ventas' });
    const primera = backend.expectOne((r) => r.params.get('categoria') === 'Ventas');
    store.filtrar({ categoria: 'Clases' });
    expect(primera.cancelled).toBe(true);
    backend.expectOne((r) => r.params.get('categoria') === 'Clases').flush([]);
    expect(store.filtro()).toEqual({ categoria: 'Clases' });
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
