import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { problemDetailInterceptor } from '../../core/api/problem-detail.interceptor';
import { BotonReportar } from './boton-reportar';

describe('BotonReportar', () => {
  let backend: HttpTestingController;
  let fixture: ComponentFixture<BotonReportar>;
  let host: HTMLElement;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [BotonReportar],
      providers: [
        provideHttpClient(withInterceptors([problemDetailInterceptor])),
        provideHttpClientTesting(),
      ],
    }).compileComponents();

    backend = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(BotonReportar);
    fixture.componentRef.setInput('publicacionId', '7');
    fixture.detectChanges();
    host = fixture.nativeElement as HTMLElement;
  });

  afterEach(() => backend.verify());

  function botonReportar(): HTMLButtonElement | undefined {
    return Array.from(host.querySelectorAll('button')).find((b) => b.textContent?.trim() === 'Reportar');
  }

  function abrirFormulario(): void {
    botonReportar()!.click();
    fixture.detectChanges();
  }

  function escribirMotivo(texto: string): void {
    const textarea = host.querySelector<HTMLTextAreaElement>('textarea')!;
    textarea.value = texto;
    textarea.dispatchEvent(new Event('input'));
    fixture.detectChanges();
  }

  function enviarFormulario(): void {
    host.querySelector('form')!.dispatchEvent(new Event('submit'));
    fixture.detectChanges();
  }

  it('al inicio solo muestra el botón Reportar, sin formulario', () => {
    expect(botonReportar()).toBeDefined();
    expect(host.querySelector('form')).toBeNull();
  });

  it('al pulsar Reportar pide el motivo', () => {
    abrirFormulario();

    expect(host.querySelector('textarea')).not.toBeNull();
    expect(host.textContent).toContain('Motivo del reporte');
  });

  it('no envía la petición si el motivo está vacío o en blanco', () => {
    abrirFormulario();
    escribirMotivo('   ');
    enviarFormulario();

    backend.expectNone('/api/publicaciones/7/reportes');
    expect(host.textContent).toContain('Indique el motivo');
  });

  it('envía solo el motivo, sin reportanteId, y confirma al terminar', () => {
    abrirFormulario();
    escribirMotivo('  Es spam  ');
    enviarFormulario();

    const req = backend.expectOne('/api/publicaciones/7/reportes');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ motivo: 'Es spam' });
    expect('reportanteId' in req.request.body).toBe(false);

    req.flush({ publicacionId: 7, estado: 'RECIBIDO' });
    fixture.detectChanges();

    expect(host.querySelector('[role="status"]')?.textContent).toContain('Reporte enviado');
    expect(host.querySelector('form')).toBeNull();
    expect(botonReportar()).toBeUndefined();
  });

  it('muestra el detalle del 400 cuando la publicación es propia y deja reintentar', () => {
    abrirFormulario();
    escribirMotivo('Es spam');
    enviarFormulario();

    backend.expectOne('/api/publicaciones/7/reportes').flush(
      {
        type: 'about:blank',
        title: 'Bad Request',
        status: 400,
        detail: 'No puede reportar su propia publicación.',
      },
      { status: 400, statusText: 'Bad Request' },
    );
    fixture.detectChanges();

    expect(host.querySelector('[role="alert"]')?.textContent).toContain(
      'No puede reportar su propia publicación.',
    );
    expect(host.querySelector('form')).not.toBeNull();
    expect(host.querySelector<HTMLButtonElement>('button[type="submit"]')!.disabled).toBe(false);
  });

  it('muestra un aviso si el servicio no está disponible (503)', () => {
    abrirFormulario();
    escribirMotivo('Es spam');
    enviarFormulario();

    backend.expectOne('/api/publicaciones/7/reportes').flush(
      { title: 'Service Unavailable', status: 503, detail: 'No se pudo enviar el reporte.' },
      { status: 503, statusText: 'Service Unavailable' },
    );
    fixture.detectChanges();

    expect(host.querySelector('[role="alert"]')?.textContent).toContain('No se pudo enviar el reporte.');
  });

  it('Cancelar cierra el formulario y descarta el motivo escrito', () => {
    abrirFormulario();
    escribirMotivo('Es spam');
    const cancelar = Array.from(host.querySelectorAll('button')).find(
      (b) => b.textContent?.trim() === 'Cancelar',
    )!;
    cancelar.click();
    fixture.detectChanges();

    expect(host.querySelector('form')).toBeNull();
    abrirFormulario();
    expect(host.querySelector<HTMLTextAreaElement>('textarea')!.value).toBe('');
  });

  it('en una publicación propia no muestra nada', () => {
    fixture.componentRef.setInput('esPropia', true);
    fixture.detectChanges();

    expect(host.querySelector('button')).toBeNull();
    expect(host.querySelector('form')).toBeNull();
  });
});
