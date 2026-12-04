import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { problemDetailInterceptor } from '../../core/api/problem-detail.interceptor';
import { AuthStore } from '../../core/auth/auth.store';
import { KeycloakDePrueba, proveerKeycloak } from '../../core/auth/sesion-de-prueba';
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
    backend.expectOne((r) => r.method === 'POST').flush({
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
});
