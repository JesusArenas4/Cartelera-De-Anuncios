import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { problemDetailInterceptor } from '../../core/api/problem-detail.interceptor';
import { Comentario } from '../../core/api/publicaciones.api';
import { ListaComentarios } from './lista-comentarios';

function comentario(id: number): Comentario {
  return {
    id,
    publicacionId: 7,
    autorId: 'a-1',
    texto: `Comentario ${id}`,
    fechaCreacion: '2026-12-01T09:00:00',
  };
}

describe('ListaComentarios', () => {
  let backend: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [ListaComentarios],
      providers: [
        provideHttpClient(withInterceptors([problemDetailInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    backend = TestBed.inject(HttpTestingController);
  });

  afterEach(() => backend.verify());

  function crear() {
    const fixture = TestBed.createComponent(ListaComentarios);
    fixture.componentRef.setInput('publicacionId', 7);
    fixture.detectChanges();
    const host = fixture.nativeElement as HTMLElement;
    const textos = () => Array.from(host.querySelectorAll('li .texto')).map((e) => e.textContent);
    const botonVerMas = () =>
      Array.from(host.querySelectorAll('button')).find((b) => b.textContent?.includes('Ver más'));
    return { fixture, host, textos, botonVerMas };
  }

  it('dice que no hay comentarios si la primera página llega vacía', async () => {
    const { fixture, host, botonVerMas } = crear();
    expect(host.textContent).toContain('Cargando comentarios…');

    backend
      .expectOne('/api/publicaciones/7/comentarios')
      .flush({ elementos: [], siguienteCursor: null });
    await fixture.whenStable();

    expect(host.textContent).toContain('Todavía no hay comentarios.');
    expect(botonVerMas()).toBeUndefined();
  });

  it('acumula páginas con "Ver más" siguiendo el cursor', async () => {
    const { fixture, textos, botonVerMas } = crear();

    backend
      .expectOne('/api/publicaciones/7/comentarios')
      .flush({ elementos: [comentario(1), comentario(2)], siguienteCursor: 'c-1' });
    await fixture.whenStable();
    expect(textos()).toEqual(['Comentario 1', 'Comentario 2']);

    botonVerMas()!.click();
    backend
      .expectOne('/api/publicaciones/7/comentarios?cursor=c-1')
      .flush({ elementos: [comentario(3)], siguienteCursor: null });
    await fixture.whenStable();

    expect(textos()).toEqual(['Comentario 1', 'Comentario 2', 'Comentario 3']);
    expect(botonVerMas()).toBeUndefined();
  });

  it('un comentario agregado a mano no se repite cuando llega en una página', async () => {
    const { fixture, textos, botonVerMas } = crear();
    backend
      .expectOne('/api/publicaciones/7/comentarios')
      .flush({ elementos: [comentario(1)], siguienteCursor: 'c-1' });
    await fixture.whenStable();

    fixture.componentInstance.agregar(comentario(9));
    await fixture.whenStable();
    expect(textos()).toEqual(['Comentario 1', 'Comentario 9']);

    botonVerMas()!.click();
    backend
      .expectOne('/api/publicaciones/7/comentarios?cursor=c-1')
      .flush({ elementos: [comentario(2), comentario(9)], siguienteCursor: null });
    await fixture.whenStable();

    expect(textos()).toEqual(['Comentario 1', 'Comentario 9', 'Comentario 2']);
  });

  it('muestra el ProblemDetail si la carga falla', async () => {
    const { fixture, host } = crear();

    backend
      .expectOne('/api/publicaciones/7/comentarios')
      .flush(
        { title: 'Not Found', status: 404, detail: 'La publicación no existe' },
        { status: 404, statusText: 'Not Found' },
      );
    await fixture.whenStable();

    expect(host.querySelector('[role="alert"]')?.textContent).toContain('La publicación no existe');
  });
});
