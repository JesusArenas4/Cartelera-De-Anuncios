import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { problemDetailInterceptor } from '../api/problem-detail.interceptor';
import { PublicacionResumen } from '../api/publicaciones.api';
import { CarteleraStore } from './cartelera.store';

function publicacion(id: number, titulo = `Anuncio ${id}`): PublicacionResumen {
  return {
    id,
    titulo,
    categoria: 'GENERAL',
    autorId: 'a-1',
    fechaCreacion: '2026-11-23T10:00:00',
  };
}

const ULTIMA = { elementos: [], siguienteCursor: null };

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

    backend.expectOne('/api/publicaciones').flush({
      elementos: [publicacion(2, 'Clases de guitarra'), publicacion(1, 'Vendo bicicleta')],
      siguienteCursor: null,
    });

    expect(store.cargando()).toBe(false);
    expect(store.total()).toBe(2);
    expect(store.publicaciones().map((p) => p.id)).toEqual([2, 1]);
    expect(store.error()).toBeNull();
    expect(store.hayMas()).toBe(false);
  });

  it('envía los dos filtros sin espacios y omite los vacíos', () => {
    store.filtrar({ categoria: ' Ventas ', autorId: 'a-1' });
    const ambos = backend.expectOne((r) => r.url === '/api/publicaciones');
    expect(ambos.request.params.get('categoria')).toBe('Ventas');
    expect(ambos.request.params.get('autorId')).toBe('a-1');
    ambos.flush(ULTIMA);
    expect(store.vacia()).toBe(true);

    store.filtrar({ categoria: '  ', autorId: '' });
    const ninguno = backend.expectOne('/api/publicaciones');
    expect(ninguno.request.params.keys()).toEqual([]);
    ninguno.flush(ULTIMA);
  });

  it('cancela la petición anterior al cambiar de filtro', () => {
    store.filtrar({ categoria: 'Ventas' });
    const primera = backend.expectOne((r) => r.params.get('categoria') === 'Ventas');
    store.filtrar({ categoria: 'Clases' });
    expect(primera.cancelled).toBe(true);
    backend.expectOne((r) => r.params.get('categoria') === 'Clases').flush(ULTIMA);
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

  it('cargar más pide la página siguiente con el cursor y la agrega al final', () => {
    store.filtrar({ categoria: 'EVENTOS' });
    backend
      .expectOne('/api/publicaciones?categoria=EVENTOS')
      .flush({ elementos: [publicacion(3), publicacion(2)], siguienteCursor: 'c-1' });
    expect(store.hayMas()).toBe(true);

    store.cargarMas();
    expect(store.cargandoMas()).toBe(true);
    const siguiente = backend.expectOne((r) => r.params.get('cursor') === 'c-1');
    // El filtro se conserva en las páginas siguientes.
    expect(siguiente.request.params.get('categoria')).toBe('EVENTOS');
    siguiente.flush({ elementos: [publicacion(1)], siguienteCursor: null });

    expect(store.cargandoMas()).toBe(false);
    expect(store.publicaciones().map((p) => p.id)).toEqual([3, 2, 1]);
    expect(store.hayMas()).toBe(false);
  });

  it('cargar más no hace nada en la última página ni mientras ya está cargando', () => {
    store.cargarMas();
    backend.expectNone('/api/publicaciones');

    store.cargar();
    backend
      .expectOne('/api/publicaciones')
      .flush({ elementos: [publicacion(2)], siguienteCursor: 'c-1' });
    store.cargarMas();
    store.cargarMas();
    backend.expectOne((r) => r.params.get('cursor') === 'c-1').flush(ULTIMA);
  });

  it('cambiar el filtro vuelve a la primera página y descarta el cursor anterior', () => {
    store.cargar();
    backend
      .expectOne('/api/publicaciones')
      .flush({ elementos: [publicacion(2)], siguienteCursor: 'c-1' });

    store.cargarMas();
    const pagina2 = backend.expectOne((r) => r.params.get('cursor') === 'c-1');
    store.filtrar({ categoria: 'EVENTOS' });

    expect(pagina2.cancelled).toBe(true);
    const primera = backend.expectOne((r) => r.params.get('categoria') === 'EVENTOS');
    expect(primera.request.params.has('cursor')).toBe(false);
    primera.flush({ elementos: [publicacion(9)], siguienteCursor: null });
    expect(store.publicaciones().map((p) => p.id)).toEqual([9]);
    expect(store.cargandoMas()).toBe(false);
  });

  it('si falla cargar más conserva lo que ya estaba y guarda el error', () => {
    store.cargar();
    backend
      .expectOne('/api/publicaciones')
      .flush({ elementos: [publicacion(2)], siguienteCursor: 'c-1' });

    store.cargarMas();
    backend
      .expectOne((r) => r.params.get('cursor') === 'c-1')
      .flush(
        { title: 'Bad Request', status: 400, detail: 'El cursor de paginación no es válido' },
        { status: 400, statusText: 'Bad Request' },
      );

    expect(store.total()).toBe(1);
    expect(store.error()?.detail).toBe('El cursor de paginación no es válido');
    expect(store.hayMas()).toBe(true);
  });

  it('quitar saca de la lista la publicación borrada y deja las demás', () => {
    const store = TestBed.inject(CarteleraStore);
    for (const id of [1, 2, 3]) {
      store.agregar({
        id,
        titulo: `Anuncio ${id}`,
        cuerpo: 'x',
        categoria: 'GENERAL',
        autorId: 'a-1',
        estado: 'VISIBLE',
        fechaCreacion: '2026-12-01T08:00:00',
      });
    }

    store.quitar(2);

    expect(store.publicaciones().map((pub) => pub.id)).toEqual([3, 1]);
  });
});
