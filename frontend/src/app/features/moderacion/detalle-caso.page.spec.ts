import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { DetalleCaso } from '../../core/api/moderacion.api';
import { problemDetailInterceptor } from '../../core/api/problem-detail.interceptor';
import { DetalleCasoPage, tramosDelTexto } from './detalle-caso.page';

const TEXTO = 'Gana dinero\nEstafa segura, deposita ya';

const CASO: DetalleCaso = {
  id: 7,
  publicacionId: 100,
  autorId: 'autor-1',
  texto: TEXTO,
  estado: 'PENDIENTE',
  creadoEn: '2026-12-07T08:00:00Z',
  cantidadReportes: 2,
  reportes: [
    { reportanteId: 'reportante-1', motivo: 'Es una estafa', reportadoEn: '2026-12-07T08:00:10Z' },
    {
      reportanteId: 'reportante-2',
      motivo: 'Pide dinero por adelantado',
      reportadoEn: '2026-12-07T08:00:20Z',
    },
  ],
  evidencias: [
    { reglaId: 'R-2', termino: 'deposita', categoriaSenal: 'fraude', inicio: 27, fin: 35 },
    { reglaId: 'R-1', termino: 'estafa', categoriaSenal: 'fraude', inicio: 12, fin: 18 },
  ],
};

describe('tramosDelTexto', () => {
  it('resalta cada término en su posición, en orden, sin perder texto', () => {
    const tramos = tramosDelTexto(TEXTO, CASO.evidencias);

    expect(tramos.map((t) => [t.texto, !!t.evidencia])).toEqual([
      ['Gana dinero\n', false],
      ['Estafa', true],
      [' segura, ', false],
      ['deposita', true],
      [' ya', false],
    ]);
    expect(tramos.map((t) => t.texto).join('')).toBe(TEXTO);
  });

  it('sin evidencias devuelve el texto entero en un solo tramo', () => {
    expect(tramosDelTexto('Vendo bicicleta', [])).toEqual([{ texto: 'Vendo bicicleta' }]);
  });

  it('ignora una evidencia fuera del texto o solapada, sin duplicar texto', () => {
    const tramos = tramosDelTexto('abcdef', [
      { reglaId: 'R-1', termino: 'abc', inicio: 0, fin: 3 },
      { reglaId: 'R-2', termino: 'bcd', inicio: 1, fin: 4 },
      { reglaId: 'R-3', termino: 'xyz', inicio: 5, fin: 99 },
    ]);

    expect(tramos.map((t) => t.texto)).toEqual(['abc', 'def']);
    expect(tramos[0].evidencia?.reglaId).toBe('R-1');
  });
});

describe('DetalleCasoPage', () => {
  let backend: HttpTestingController;
  let fixture: ComponentFixture<DetalleCasoPage>;
  let host: HTMLElement;

  async function crear(id: string): Promise<void> {
    await TestBed.configureTestingModule({
      imports: [DetalleCasoPage],
      providers: [
        provideRouter([]),
        provideHttpClient(withInterceptors([problemDetailInterceptor])),
        provideHttpClientTesting(),
        {
          provide: ActivatedRoute,
          useValue: { snapshot: { paramMap: convertToParamMap({ id }) } },
        },
      ],
    }).compileComponents();
    backend = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(DetalleCasoPage);
    host = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
  }

  afterEach(() => {
    backend.verify();
  });

  function texto(selector: string): string {
    return host.querySelector(selector)?.textContent?.replace(/\s+/g, ' ').trim() ?? '';
  }

  it('muestra juntos el texto con los términos resaltados, los motivos y quién reportó', async () => {
    await crear('7');
    backend.expectOne('/api/moderacion/casos/7').flush(CASO);
    fixture.detectChanges();

    expect(host.querySelector('.texto')?.textContent).toBe(TEXTO);
    const marcas = Array.from(host.querySelectorAll('.texto mark')).map((m) => m.textContent);
    expect(marcas).toEqual(['Estafa', 'deposita']);

    const terminos = Array.from(host.querySelectorAll('.terminos li')).map((li) =>
      li.textContent?.replace(/\s+/g, ' ').trim(),
    );
    expect(terminos[0]).toContain('«deposita» (fraude)');

    const reportantes = Array.from(host.querySelectorAll('.reportante')).map((r) => r.textContent);
    expect(reportantes).toEqual(['reportante-1', 'reportante-2']);
    const motivos = Array.from(host.querySelectorAll('.motivo')).map((m) => m.textContent);
    expect(motivos).toEqual(['Es una estafa', 'Pide dinero por adelantado']);
    expect(texto('#titulo-reportes')).toBe('Reportes (2)');
  });

  it('un caso inexistente muestra el detalle del 404', async () => {
    await crear('999');
    backend
      .expectOne('/api/moderacion/casos/999')
      .flush(
        { title: 'Not Found', status: 404, detail: 'No existe el caso 999' },
        { status: 404, statusText: 'Not Found' },
      );
    fixture.detectChanges();

    expect(texto('[role="alert"]')).toBe('No existe el caso 999');
    expect(host.querySelector('.texto')).toBeNull();
  });

  it('un autor ve el 403 del backend y nada del caso', async () => {
    await crear('7');
    backend.expectOne('/api/moderacion/casos/7').flush(
      {
        title: 'Forbidden',
        status: 403,
        detail: 'No tiene permiso para realizar esta operación.',
      },
      { status: 403, statusText: 'Forbidden' },
    );
    fixture.detectChanges();

    expect(texto('[role="alert"]')).toBe('No tiene permiso para realizar esta operación.');
    expect(host.querySelector('.reportante')).toBeNull();
  });

  it('un id que no es número no llega al backend', async () => {
    await crear('abc');
    fixture.detectChanges();

    backend.expectNone(() => true);
    expect(texto('[role="alert"]')).toBe('El identificador del caso no es válido.');
  });

  it('un caso pendiente se cierra sin acción y muestra la decisión en lugar del formulario', async () => {
    await crear('7');
    backend.expectOne('/api/moderacion/casos/7').flush(CASO);
    fixture.detectChanges();

    const area = host.querySelector<HTMLTextAreaElement>('#res-justificacion')!;
    area.value = 'Es una oferta real, no una estafa.';
    area.dispatchEvent(new Event('input'));
    host.querySelector('app-formulario-resolucion form')!.dispatchEvent(new Event('submit'));

    backend.expectOne('/api/moderacion/casos/7/resolucion').flush({
      casoId: 7,
      decision: 'SIN_ACCION',
      moderadorId: 'mod-1',
      justificacion: 'Es una oferta real, no una estafa.',
      fecha: '2026-12-10T15:00:00Z',
    });
    fixture.detectChanges();

    expect(texto('.resuelto')).toContain('Es una oferta real, no una estafa.');
    expect(host.querySelector('app-formulario-resolucion')).toBeNull();
    expect(texto('.meta')).toContain('Resuelto');
  });

  it('al ocultar avisa que la publicación quedó oculta', async () => {
    await crear('7');
    backend.expectOne('/api/moderacion/casos/7').flush(CASO);
    fixture.detectChanges();

    host.querySelector<HTMLInputElement>('input[value="OCULTAR_PUBLICACION"]')!.click();
    const area = host.querySelector<HTMLTextAreaElement>('#res-justificacion')!;
    area.value = 'Es una estafa.';
    area.dispatchEvent(new Event('input'));
    host.querySelector('app-formulario-resolucion form')!.dispatchEvent(new Event('submit'));

    backend.expectOne('/api/moderacion/casos/7/resolucion').flush({
      casoId: 7,
      decision: 'OCULTAR_PUBLICACION',
      moderadorId: 'mod-1',
      justificacion: 'Es una estafa.',
      fecha: '2026-12-10T15:00:00Z',
    });
    fixture.detectChanges();

    expect(texto('.resuelto')).toContain('Publicación ocultada y caso cerrado');
    expect(texto('.resuelto')).not.toContain('sin acción');
  });

  it('un caso ya resuelto no muestra el formulario', async () => {
    await crear('7');
    backend.expectOne('/api/moderacion/casos/7').flush({ ...CASO, estado: 'RESUELTO' });
    fixture.detectChanges();

    expect(host.querySelector('app-formulario-resolucion')).toBeNull();
  });
});
