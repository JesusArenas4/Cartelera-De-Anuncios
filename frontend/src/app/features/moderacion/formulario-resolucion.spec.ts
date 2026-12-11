import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Resolucion } from '../../core/api/moderacion.api';
import { problemDetailInterceptor } from '../../core/api/problem-detail.interceptor';
import { FormularioResolucion } from './formulario-resolucion';

describe('FormularioResolucion', () => {
  let backend: HttpTestingController;
  let fixture: ComponentFixture<FormularioResolucion>;
  let host: HTMLElement;
  let emitidas: Resolucion[];

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [FormularioResolucion],
      providers: [
        provideHttpClient(withInterceptors([problemDetailInterceptor])),
        provideHttpClientTesting(),
      ],
    }).compileComponents();

    backend = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(FormularioResolucion);
    fixture.componentRef.setInput('casoId', 7);
    emitidas = [];
    fixture.componentInstance.resuelto.subscribe((r) => emitidas.push(r));
    host = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
  });

  afterEach(() => backend.verify());

  function escribir(valor: string): void {
    const area = host.querySelector<HTMLTextAreaElement>('#res-justificacion')!;
    area.value = valor;
    area.dispatchEvent(new Event('input'));
  }

  function enviar(): void {
    host.querySelector('form')!.dispatchEvent(new Event('submit'));
    fixture.detectChanges();
  }

  it('sin justificación no llama al backend y avisa', () => {
    escribir('   ');
    enviar();

    backend.expectNone('/api/moderacion/casos/7/resolucion');
    expect(host.querySelector('.aviso')?.textContent).toContain('Escribe por qué');
  });

  it('envía SIN_ACCION con la justificación recortada y emite la decisión', () => {
    escribir('  El término se usa en sentido literal.  ');
    enviar();

    const peticion = backend.expectOne('/api/moderacion/casos/7/resolucion');
    expect(peticion.request.method).toBe('POST');
    expect(peticion.request.body).toEqual({
      decision: 'SIN_ACCION',
      justificacion: 'El término se usa en sentido literal.',
    });
    const decision: Resolucion = {
      casoId: 7,
      decision: 'SIN_ACCION',
      moderadorId: 'mod-1',
      justificacion: 'El término se usa en sentido literal.',
      fecha: '2026-12-10T15:00:00Z',
    };
    peticion.flush(decision);

    expect(emitidas).toEqual([decision]);
  });

  it('al elegir ocultar cambia el botón y envía OCULTAR_PUBLICACION', () => {
    host.querySelector<HTMLInputElement>('input[value="OCULTAR_PUBLICACION"]')!.click();
    fixture.detectChanges();
    expect(host.querySelector('button')?.textContent?.trim()).toBe('Ocultar y cerrar el caso');
    expect(host.querySelector('.ayuda')?.textContent).toContain('no se borra');

    escribir('Es una estafa confirmada.');
    enviar();

    const peticion = backend.expectOne('/api/moderacion/casos/7/resolucion');
    expect(peticion.request.body).toEqual({
      decision: 'OCULTAR_PUBLICACION',
      justificacion: 'Es una estafa confirmada.',
    });
    peticion.flush({
      casoId: 7,
      decision: 'OCULTAR_PUBLICACION',
      moderadorId: 'mod-1',
      justificacion: 'Es una estafa confirmada.',
      fecha: '2026-12-10T15:00:00Z',
    });
    expect(emitidas.map((r) => r.decision)).toEqual(['OCULTAR_PUBLICACION']);
  });

  it('ocultar también exige justificación', () => {
    host.querySelector<HTMLInputElement>('input[value="OCULTAR_PUBLICACION"]')!.click();
    enviar();

    backend.expectNone('/api/moderacion/casos/7/resolucion');
    expect(host.querySelector('.aviso')).not.toBeNull();
  });

  it('si otro moderador lo resolvió antes muestra el 409 del backend', () => {
    escribir('Motivo');
    enviar();

    backend
      .expectOne('/api/moderacion/casos/7/resolucion')
      .flush(
        { title: 'Conflict', status: 409, detail: 'El caso 7 ya fue resuelto por otro moderador.' },
        { status: 409, statusText: 'Conflict' },
      );
    fixture.detectChanges();

    expect(host.querySelector('[role="alert"]')?.textContent?.trim()).toBe(
      'El caso 7 ya fue resuelto por otro moderador.',
    );
    expect(emitidas).toEqual([]);
    expect(host.querySelector('button')?.hasAttribute('disabled')).toBe(false);
  });
});
