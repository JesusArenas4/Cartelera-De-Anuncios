import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { problemDetailInterceptor } from '../../core/api/problem-detail.interceptor';
import { AuthStore } from '../../core/auth/auth.store';
import { KeycloakDePrueba, proveerKeycloak } from '../../core/auth/sesion-de-prueba';
import { CarteleraStore } from '../../core/estado/cartelera.store';
import { DetallePublicacionPage } from './detalle-publicacion.page';

describe('DetallePublicacionPage', () => {
  let backend: HttpTestingController;

  /** Arma el módulo con una sesión del rol dado (HU-08): por defecto, un autor. */
  async function configurar(roles: string[]): Promise<void> {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      imports: [DetallePublicacionPage],
      providers: [
        proveerKeycloak(new KeycloakDePrueba({ sub: 'a-1', roles })),
        provideRouter([]),
        provideHttpClient(withInterceptors([problemDetailInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    await TestBed.inject(AuthStore).iniciar();
    backend = TestBed.inject(HttpTestingController);
  }

  beforeEach(() => configurar(['autor']));

  afterEach(() => backend.verify());

  function crear(id: string) {
    const fixture = TestBed.createComponent(DetallePublicacionPage);
    fixture.componentRef.setInput('id', id);
    fixture.detectChanges();
    return { fixture, host: fixture.nativeElement as HTMLElement };
  }

  it('muestra "Cargando…" y luego el contenido completo', async () => {
    const { fixture, host } = crear('7');
    expect(host.textContent).toContain('Cargando…');

    backend.expectOne('/api/publicaciones/7').flush({
      id: 7,
      titulo: 'Clases de guitarra',
      cuerpo: 'Martes y jueves\nen la biblioteca',
      categoria: 'SERVICIOS',
      autorId: 'a-1',
      estado: 'VISIBLE',
      fechaCreacion: '2026-12-01T08:30:00',
    });
    await fixture.whenStable();

    backend
      .expectOne('/api/publicaciones/7/comentarios')
      .flush({ elementos: [], siguienteCursor: null });
    await fixture.whenStable();

    expect(host.querySelector('h1')?.textContent).toBe('Clases de guitarra');
    expect(host.querySelector('.cuerpo')?.textContent).toContain('Martes y jueves');
    expect(host.textContent).toContain('SERVICIOS');
    expect(host.textContent).not.toContain('Cargando…');
  });

  it('con imágenes muestra la galería y pide cada una por su posición (HU-10)', async () => {
    const { fixture, host } = crear('7');
    backend.expectOne('/api/publicaciones/7').flush({
      id: 7,
      titulo: 'Bicicleta',
      cuerpo: 'De ruta',
      categoria: 'GENERAL',
      autorId: 'otro',
      estado: 'VISIBLE',
      fechaCreacion: '2026-12-01T08:30:00',
      imagenes: ['publicaciones/a.jpg', 'publicaciones/b.png'],
    });
    await fixture.whenStable();

    expect(host.querySelector('app-galeria-imagenes')).not.toBeNull();
    backend
      .expectOne('/api/publicaciones/7/imagenes/0')
      .flush(null, { status: 404, statusText: 'Not Found' });
    backend
      .expectOne('/api/publicaciones/7/imagenes/1')
      .flush(null, { status: 404, statusText: 'Not Found' });
    backend
      .expectOne('/api/publicaciones/7/comentarios')
      .flush({ elementos: [], siguienteCursor: null });
    await fixture.whenStable();
  });

  it('sin imágenes no muestra la galería ni pide nada más', async () => {
    const { fixture, host } = crear('8');
    backend.expectOne('/api/publicaciones/8').flush({
      id: 8,
      titulo: 'Sin fotos',
      cuerpo: 'Solo texto',
      categoria: 'GENERAL',
      autorId: 'otro',
      estado: 'VISIBLE',
      fechaCreacion: '2026-12-01T08:30:00',
      imagenes: [],
    });
    await fixture.whenStable();
    backend
      .expectOne('/api/publicaciones/8/comentarios')
      .flush({ elementos: [], siguienteCursor: null });
    await fixture.whenStable();

    expect(host.querySelector('app-galeria-imagenes')).toBeNull();
  });

  it('con 404 dice que no está disponible, sin distinguir si fue ocultada', async () => {
    const { fixture, host } = crear('9');

    backend
      .expectOne('/api/publicaciones/9')
      .flush(
        { title: 'Not Found', status: 404, detail: 'La publicación no existe' },
        { status: 404, statusText: 'Not Found' },
      );
    await fixture.whenStable();

    expect(host.textContent).toContain('no existe o ya no está disponible');
    expect(host.querySelector('[role="alert"]')).toBeNull();
  });

  it('con otro error muestra el detalle del ProblemDetail', async () => {
    const { fixture, host } = crear('7');

    backend
      .expectOne('/api/publicaciones/7')
      .flush(
        { title: 'Service Unavailable', status: 503, detail: 'Intente más tarde' },
        { status: 503, statusText: 'Service Unavailable' },
      );
    await fixture.whenStable();

    expect(host.querySelector('[role="alert"]')?.textContent).toContain('Intente más tarde');
  });

  it('al cambiar el id de la ruta cancela la petición anterior y carga la nueva', async () => {
    const { fixture } = crear('7');
    const primera = backend.expectOne('/api/publicaciones/7');

    fixture.componentRef.setInput('id', '8');
    fixture.detectChanges();
    await fixture.whenStable();

    expect(primera.cancelled).toBe(true);
    backend.expectOne('/api/publicaciones/8').flush({
      id: 8,
      titulo: 'Otra',
      cuerpo: 'x',
      categoria: 'GENERAL',
      autorId: 'a-1',
      estado: 'VISIBLE',
      fechaCreacion: '2026-12-01T08:30:00',
    });
    await fixture.whenStable();
    backend
      .expectOne('/api/publicaciones/8/comentarios')
      .flush({ elementos: [], siguienteCursor: null });
  });

  it('un comentario nuevo aparece en la lista sin recargar', async () => {
    const { fixture, host } = crear('7');
    backend.expectOne('/api/publicaciones/7').flush({
      id: 7,
      titulo: 'Clases de guitarra',
      cuerpo: 'x',
      categoria: 'SERVICIOS',
      autorId: 'a-1',
      estado: 'VISIBLE',
      fechaCreacion: '2026-12-01T08:30:00',
    });
    await fixture.whenStable();
    backend
      .expectOne('/api/publicaciones/7/comentarios')
      .flush({ elementos: [], siguienteCursor: null });
    await fixture.whenStable();

    const area = host.querySelector<HTMLTextAreaElement>('#comentario-texto')!;
    area.value = '¿Sigue disponible?';
    area.dispatchEvent(new Event('input'));
    host.querySelector('app-formulario-comentario form')!.dispatchEvent(new Event('submit'));
    backend
      .expectOne((r) => r.method === 'POST')
      .flush({
        id: 1,
        publicacionId: 7,
        autorId: 'a-1',
        texto: '¿Sigue disponible?',
        fechaCreacion: '2026-12-03T10:00:00',
      });
    await fixture.whenStable();

    expect(host.querySelector('[aria-label="Comentarios"]')?.textContent).toContain(
      '¿Sigue disponible?',
    );
  });

  it('el moderador lee la publicación y sus comentarios, pero no ve el formulario para comentar', async () => {
    await configurar(['moderador']);
    const { fixture, host } = crear('7');
    backend.expectOne('/api/publicaciones/7').flush({
      id: 7,
      titulo: 'Clases de guitarra',
      cuerpo: 'x',
      categoria: 'SERVICIOS',
      autorId: 'a-1',
      estado: 'VISIBLE',
      fechaCreacion: '2026-12-01T08:30:00',
    });
    await fixture.whenStable();
    backend
      .expectOne('/api/publicaciones/7/comentarios')
      .flush({ elementos: [], siguienteCursor: null });
    await fixture.whenStable();

    expect(host.querySelector('h1')?.textContent).toContain('Clases de guitarra');
    expect(host.querySelector('app-lista-comentarios')).not.toBeNull();
    expect(host.querySelector('app-formulario-comentario')).toBeNull();
  });

  describe('eliminar (HU-03)', () => {
    /** Abre el detalle de la publicación 7 escrita por `autorId` y responde sus dos peticiones. */
    async function abrir(autorId: string) {
      const { fixture, host } = crear('7');
      backend.expectOne('/api/publicaciones/7').flush({
        id: 7,
        titulo: 'Bicicleta',
        cuerpo: 'Poco uso',
        categoria: 'COMPRA_VENTA',
        autorId,
        estado: 'VISIBLE',
        fechaCreacion: '2026-12-01T08:30:00',
      });
      await fixture.whenStable();
      backend
        .expectOne('/api/publicaciones/7/comentarios')
        .flush({ elementos: [], siguienteCursor: null });
      await fixture.whenStable();
      return { fixture, host };
    }

    function boton(host: HTMLElement, texto: string): HTMLButtonElement | undefined {
      return Array.from(host.querySelectorAll('button')).find((b) =>
        b.textContent?.includes(texto),
      );
    }

    it('el autor de la publicación la elimina después de confirmar y vuelve a la cartelera', async () => {
      const navegar = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
      const cartelera = TestBed.inject(CarteleraStore);
      cartelera.agregar({
        id: 7,
        titulo: 'Bicicleta',
        cuerpo: 'Poco uso',
        categoria: 'COMPRA_VENTA',
        autorId: 'a-1',
        estado: 'VISIBLE',
        fechaCreacion: '2026-12-01T08:30:00',
      });
      const { fixture, host } = await abrir('a-1');

      boton(host, 'Eliminar publicación')!.click();
      fixture.detectChanges();
      expect(host.textContent).toContain('También se borrarán sus comentarios');
      backend.expectNone((r) => r.method === 'DELETE');

      boton(host, 'Sí, eliminar')!.click();
      const req = backend.expectOne('/api/publicaciones/7');
      expect(req.request.method).toBe('DELETE');
      req.flush(null, { status: 204, statusText: 'No Content' });
      await fixture.whenStable();

      expect(cartelera.total()).toBe(0);
      expect(navegar).toHaveBeenCalledWith('/cartelera');
    });

    it('cancelar no borra nada', async () => {
      const { fixture, host } = await abrir('a-1');

      boton(host, 'Eliminar publicación')!.click();
      fixture.detectChanges();
      boton(host, 'Cancelar')!.click();
      fixture.detectChanges();

      backend.expectNone((r) => r.method === 'DELETE');
      expect(boton(host, 'Eliminar publicación')).toBeDefined();
    });

    it('en la publicación de otro autor no aparece el botón', async () => {
      const { host } = await abrir('otro-autor');

      expect(boton(host, 'Eliminar publicación')).toBeUndefined();
    });

    it('el moderador no ve el botón de eliminar', async () => {
      await configurar(['moderador']);
      const { host } = await abrir('a-1');

      expect(boton(host, 'Eliminar publicación')).toBeUndefined();
    });

    it('el moderador borra lo ajeno solo después de escribir la justificación (HU-22)', async () => {
      await configurar(['moderador']);
      const navegar = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
      const { fixture, host } = await abrir('otro-autor');

      boton(host, 'Eliminar como moderador')!.click();
      fixture.detectChanges();
      boton(host, 'Confirmar y eliminar')!.click();
      fixture.detectChanges();
      backend.expectNone((r) => r.method === 'DELETE');
      expect(host.textContent).toContain('La justificación es obligatoria.');

      const campo = host.querySelector<HTMLTextAreaElement>('#justificacion')!;
      campo.value = 'Estafa confirmada';
      campo.dispatchEvent(new Event('input'));
      boton(host, 'Confirmar y eliminar')!.click();

      const req = backend.expectOne('/api/publicaciones/7');
      expect(req.request.method).toBe('DELETE');
      expect(req.request.body).toEqual({ justificacion: 'Estafa confirmada' });
      req.flush(null, { status: 204, statusText: 'No Content' });
      await fixture.whenStable();

      expect(navegar).toHaveBeenCalledWith('/cartelera');
    });

    it('si el servicio rechaza la justificación (400) muestra su detalle', async () => {
      await configurar(['moderador']);
      const { fixture, host } = await abrir('otro-autor');

      boton(host, 'Eliminar como moderador')!.click();
      fixture.detectChanges();
      const campo = host.querySelector<HTMLTextAreaElement>('#justificacion')!;
      campo.value = 'x';
      campo.dispatchEvent(new Event('input'));
      boton(host, 'Confirmar y eliminar')!.click();
      backend.expectOne('/api/publicaciones/7').flush(
        {
          title: 'Bad Request',
          status: 400,
          detail: 'La justificación es obligatoria para editar o borrar contenido ajeno',
        },
        { status: 400, statusText: 'Bad Request' },
      );
      await fixture.whenStable();

      expect(host.querySelector('[role="alert"]')?.textContent).toContain(
        'La justificación es obligatoria para editar',
      );
      expect(host.querySelector('h1')?.textContent).toContain('Bicicleta');
    });

    it('el autor no ve el botón de moderador en lo ajeno', async () => {
      const { host } = await abrir('otro-autor');

      expect(boton(host, 'Eliminar como moderador')).toBeUndefined();
    });

    it('si el servicio responde 403 lo dice y la publicación sigue en pantalla', async () => {
      const { fixture, host } = await abrir('a-1');

      boton(host, 'Eliminar publicación')!.click();
      fixture.detectChanges();
      boton(host, 'Sí, eliminar')!.click();
      backend
        .expectOne('/api/publicaciones/7')
        .flush({ title: 'Forbidden', status: 403 }, { status: 403, statusText: 'Forbidden' });
      await fixture.whenStable();

      expect(host.querySelector('[role="alert"]')?.textContent).toContain('No puedes eliminar');
      expect(host.querySelector('h1')?.textContent).toContain('Bicicleta');
    });
  });
});
