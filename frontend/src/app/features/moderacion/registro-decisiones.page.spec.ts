import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { RegistroDecisiones } from '../../core/api/moderacion.api';
import { problemDetailInterceptor } from '../../core/api/problem-detail.interceptor';
import { RegistroDecisionesPage } from './registro-decisiones.page';

const URL = (pagina: number) => `/api/moderacion/decisiones?pagina=${pagina}&tamano=20`;

function decision(id: number, justificacion: string, moderadorId = 'mod-1') {
  return {
    id,
    casoId: id * 10,
    publicacionId: 100 + id,
    autorId: 'autor-1',
    decision: 'SIN_ACCION' as const,
    moderadorId,
    justificacion,
    fecha: `2026-12-10T1${id}:00:00Z`,
  };
}

const PAGINA: RegistroDecisiones = {
  elementos: [decision(3, 'Tercera', 'mod-2'), decision(2, 'Segunda'), decision(1, 'Primera')],
  pagina: 0,
  tamano: 20,
  total: 23,
  hayMas: true,
};

describe('RegistroDecisionesPage', () => {
  let backend: HttpTestingController;
  let fixture: ComponentFixture<RegistroDecisionesPage>;
  let host: HTMLElement;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [RegistroDecisionesPage],
      providers: [
        provideRouter([]),
        provideHttpClient(withInterceptors([problemDetailInterceptor])),
        provideHttpClientTesting(),
      ],
    }).compileComponents();
    backend = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(RegistroDecisionesPage);
    host = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
  });

  afterEach(() => backend.verify());

  function columna(selector: string): string[] {
    return Array.from(host.querySelectorAll(selector)).map((c) => c.textContent?.trim() ?? '');
  }

  it('muestra fecha, moderador, decisión, justificación y caso en el orden del servidor', () => {
    backend.expectOne(URL(0)).flush(PAGINA);
    fixture.detectChanges();

    expect(columna('.justificacion')).toEqual(['Tercera', 'Segunda', 'Primera']);
    expect(columna('.moderador')).toEqual(['mod-2', 'mod-1', 'mod-1']);
    expect(columna('.tipo')).toEqual(['Sin acción', 'Sin acción', 'Sin acción']);
    expect(host.querySelector('.decision time')?.getAttribute('datetime')).toBe(
      '2026-12-10T13:00:00Z',
    );
    expect(host.querySelector('.decision a')?.getAttribute('href')).toBe('/moderacion/casos/30');
    expect(host.querySelector('.total')?.textContent).toContain('23 decisiones registradas');
  });

  it('una decisión de ocultar enlaza a la publicación oculta y se lee en español (HU-21)', () => {
    backend.expectOne(URL(0)).flush({
      ...PAGINA,
      elementos: [
        { ...decision(4, 'Estafa confirmada'), decision: 'OCULTAR_PUBLICACION' },
        decision(1, 'Primera'),
      ],
    });
    fixture.detectChanges();

    expect(columna('.tipo')).toEqual(['Ocultar publicación', 'Sin acción']);
    const enlaces = host.querySelectorAll<HTMLAnchorElement>('a.oculta');
    expect(enlaces).toHaveLength(1);
    expect(enlaces[0].getAttribute('href')).toBe('/moderacion/ocultas/104');
    expect(enlaces[0].textContent).toContain('ver publicación oculta #104');
  });

  it('no ofrece ningún control para editar ni borrar', () => {
    backend.expectOne(URL(0)).flush(PAGINA);
    fixture.detectChanges();

    const botones = columna('button');
    expect(botones).toEqual(['Anterior', 'Siguiente']);
    expect(host.querySelector('input, textarea, form')).toBeNull();
  });

  it('pasa a la página siguiente', () => {
    backend.expectOne(URL(0)).flush(PAGINA);
    fixture.detectChanges();

    (host.querySelectorAll('nav button')[1] as HTMLButtonElement).click();
    backend
      .expectOne(URL(1))
      .flush({ ...PAGINA, elementos: [decision(4, 'Vieja')], pagina: 1, hayMas: false });
    fixture.detectChanges();

    expect(columna('.justificacion')).toEqual(['Vieja']);
    expect((host.querySelectorAll('nav button')[1] as HTMLButtonElement).disabled).toBe(true);
  });

  it('un registro vacío lo dice', () => {
    backend.expectOne(URL(0)).flush({ ...PAGINA, elementos: [], total: 0, hayMas: false });
    fixture.detectChanges();

    expect(host.textContent).toContain('Todavía no hay decisiones.');
    expect(host.querySelector('nav')).toBeNull();
  });

  it('un autor ve el 403 del backend', () => {
    backend.expectOne(URL(0)).flush(
      {
        title: 'Forbidden',
        status: 403,
        detail: 'No tiene permiso para realizar esta operación.',
      },
      { status: 403, statusText: 'Forbidden' },
    );
    fixture.detectChanges();

    expect(host.querySelector('[role="alert"]')?.textContent?.trim()).toBe(
      'No tiene permiso para realizar esta operación.',
    );
    expect(host.querySelector('table')).toBeNull();
  });
});
