import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { problemDetailInterceptor } from '../../core/api/problem-detail.interceptor';
import { PublicacionOcultaPage } from './publicacion-oculta.page';

describe('PublicacionOcultaPage (HU-21)', () => {
  let backend: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [PublicacionOcultaPage],
      providers: [
        provideRouter([]),
        provideHttpClient(withInterceptors([problemDetailInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    backend = TestBed.inject(HttpTestingController);
  });

  afterEach(() => backend.verify());

  function crear(id: string) {
    const fixture = TestBed.createComponent(PublicacionOcultaPage);
    fixture.componentRef.setInput('id', id);
    fixture.detectChanges();
    return { fixture, host: fixture.nativeElement as HTMLElement };
  }

  it('pide GET /api/publicaciones/ocultas/{id} y muestra el texto retirado', async () => {
    const { fixture, host } = crear('7');
    expect(host.textContent).toContain('Cargando…');

    backend.expectOne('/api/publicaciones/ocultas/7').flush({
      id: 7,
      titulo: 'Retirada',
      cuerpo: 'Texto que se ocultó',
      categoria: 'GENERAL',
      autorId: 'a-1',
      estado: 'OCULTA',
      fechaCreacion: '2026-12-01T08:30:00',
    });
    await fixture.whenStable();

    expect(host.querySelector('h1')?.textContent).toContain('Retirada');
    expect(host.textContent).toContain('Texto que se ocultó');
    expect(host.textContent).toContain('Oculta por moderación');
    expect(host.textContent).toContain('a-1');
  });

  it('con 404 dice que no existe o ya no está oculta', async () => {
    const { fixture, host } = crear('7');

    backend
      .expectOne('/api/publicaciones/ocultas/7')
      .flush({ title: 'Not Found', status: 404 }, { status: 404, statusText: 'Not Found' });
    await fixture.whenStable();

    expect(host.textContent).toContain('no existe o ya no está oculta');
  });

  it('con 403 muestra el detalle del servicio', async () => {
    const { fixture, host } = crear('7');

    backend
      .expectOne('/api/publicaciones/ocultas/7')
      .flush(
        {
          title: 'Forbidden',
          status: 403,
          detail: 'No tiene permiso para realizar esta operación.',
        },
        { status: 403, statusText: 'Forbidden' },
      );
    await fixture.whenStable();

    expect(host.querySelector('[role="alert"]')?.textContent).toContain('No tiene permiso');
  });
});
