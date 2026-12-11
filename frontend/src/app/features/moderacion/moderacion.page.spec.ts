import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { problemDetailInterceptor } from '../../core/api/problem-detail.interceptor';
import { INTERVALO_SONDEO_MS } from '../../core/estado/cola-moderacion.store';
import { ModeracionPage } from './moderacion.page';

const URL = '/api/moderacion/casos?pagina=0';

describe('ModeracionPage', () => {
  let backend: HttpTestingController;
  let fixture: ComponentFixture<ModeracionPage>;
  let host: HTMLElement;

  beforeEach(async () => {
    vi.useFakeTimers();
    await TestBed.configureTestingModule({
      imports: [ModeracionPage],
      providers: [
        provideRouter([]),
        provideHttpClient(withInterceptors([problemDetailInterceptor])),
        provideHttpClientTesting(),
      ],
    }).compileComponents();
    backend = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ModeracionPage);
    host = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
    vi.advanceTimersByTime(0);
  });

  afterEach(() => {
    fixture.destroy();
    backend.verify();
    vi.useRealTimers();
  });

  function contador(): string {
    return host.querySelector('.contador')?.textContent?.replace(/\s+/g, ' ').trim() ?? '';
  }

  it('muestra los casos en el orden del servidor, con reportes y evidencias, y el contador', () => {
    backend.expectOne(URL).flush({
      elementos: [
        {
          id: 1,
          publicacionId: 100,
          autorId: 'autor-1',
          texto: 'Gana dinero\nEstafa segura',
          creadoEn: '2026-12-07T08:00:00Z',
          cantidadReportes: 0,
          reportes: [],
          evidencias: [
            { reglaId: 'R-1', termino: 'estafa', categoriaSenal: 'fraude', inicio: 12, fin: 18 },
          ],
        },
        {
          id: 2,
          publicacionId: 200,
          autorId: 'autor-2',
          texto: 'Vendo bicicleta',
          creadoEn: '2026-12-07T09:00:00Z',
          cantidadReportes: 2,
          reportes: [
            { motivo: 'Es spam', reportadoEn: '2026-12-07T09:00:00Z' },
            { motivo: 'Repetido', reportadoEn: '2026-12-07T09:05:00Z' },
          ],
          evidencias: [],
        },
      ],
      pagina: 0,
      tamano: 20,
      totalPendientes: 2,
      hayMas: false,
    });
    fixture.detectChanges();

    const casos = Array.from(host.querySelectorAll('li.caso'));
    expect(casos.map((c) => c.querySelector('strong')?.textContent)).toEqual([
      'Publicación #100',
      'Publicación #200',
    ]);
    expect(casos[0].textContent).toContain('«estafa»');
    expect(casos[1].textContent).toContain('2 reportes');
    expect(casos[1].textContent).toContain('Repetido');
    expect(contador()).toBe('2 casos pendientes');
  });

  it('el contador se actualiza solo cuando llega un caso nuevo', () => {
    backend
      .expectOne(URL)
      .flush({ elementos: [], pagina: 0, tamano: 20, totalPendientes: 0, hayMas: false });
    fixture.detectChanges();
    expect(contador()).toBe('0 casos pendientes');
    expect(host.textContent).toContain('No hay casos pendientes.');

    vi.advanceTimersByTime(INTERVALO_SONDEO_MS);
    backend.expectOne(URL).flush({
      elementos: [
        {
          id: 9,
          publicacionId: 900,
          autorId: 'autor-1',
          texto: 'Nuevo',
          creadoEn: '2026-12-07T10:00:00Z',
          cantidadReportes: 1,
          reportes: [{ motivo: 'Ofensivo', reportadoEn: '2026-12-07T10:00:00Z' }],
          evidencias: [],
        },
      ],
      pagina: 0,
      tamano: 20,
      totalPendientes: 1,
      hayMas: false,
    });
    fixture.detectChanges();

    expect(contador()).toBe('1 caso pendiente');
  });

  it('si el backend responde 403 muestra su detalle', () => {
    backend.expectOne(URL).flush(
      {
        title: 'Forbidden',
        status: 403,
        detail: 'No tiene permiso para realizar esta operación.',
      },
      { status: 403, statusText: 'Forbidden' },
    );
    fixture.detectChanges();

    expect(host.querySelector('[role="alert"]')?.textContent).toContain(
      'No tiene permiso para realizar esta operación.',
    );
  });

  it('al salir de la página deja de consultar', () => {
    backend
      .expectOne(URL)
      .flush({ elementos: [], pagina: 0, tamano: 20, totalPendientes: 0, hayMas: false });
    fixture.destroy();

    vi.advanceTimersByTime(INTERVALO_SONDEO_MS * 2);

    backend.expectNone(URL);
  });

  it('enlaza al registro de decisiones', () => {
    backend.expectOne(URL).flush({ elementos: [], pagina: 0, tamano: 20, totalPendientes: 0, hayMas: false });
    fixture.detectChanges();

    const enlace = Array.from(host.querySelectorAll('a')).find((a) =>
      a.textContent?.includes('registro de decisiones'),
    );
    expect(enlace?.getAttribute('href')).toBe('/moderacion/decisiones');
  });
});
