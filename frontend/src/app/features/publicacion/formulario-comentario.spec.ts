import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { problemDetailInterceptor } from '../../core/api/problem-detail.interceptor';
import { Comentario } from '../../core/api/publicaciones.api';
import { FormularioComentario } from './formulario-comentario';

describe('FormularioComentario', () => {
  let backend: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [FormularioComentario],
      providers: [
        provideHttpClient(withInterceptors([problemDetailInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    backend = TestBed.inject(HttpTestingController);
  });

  afterEach(() => backend.verify());

  function crear() {
    const fixture = TestBed.createComponent(FormularioComentario);
    fixture.componentRef.setInput('publicacionId', 7);
    fixture.detectChanges();
    const host = fixture.nativeElement as HTMLElement;
    const escribir = (texto: string) => {
      const area = host.querySelector<HTMLTextAreaElement>('#comentario-texto')!;
      area.value = texto;
      area.dispatchEvent(new Event('input'));
    };
    const enviar = () => host.querySelector('form')!.dispatchEvent(new Event('submit'));
    return { fixture, host, escribir, enviar };
  }

  it('no envía un comentario vacío', async () => {
    const { fixture, host, escribir, enviar } = crear();

    escribir('   ');
    enviar();
    await fixture.whenStable();

    backend.expectNone('/api/publicaciones/7/comentarios');
    expect(host.textContent).toContain('Escriba un comentario.');
  });

  it('envía solo el texto sin espacios, limpia el formulario y avisa con comentado', async () => {
    const { fixture, host, escribir, enviar } = crear();
    const recibidos: Comentario[] = [];
    fixture.componentInstance.comentado.subscribe((c) => recibidos.push(c));

    escribir('  ¿Sigue disponible?  ');
    enviar();
    const req = backend.expectOne('/api/publicaciones/7/comentarios');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ texto: '¿Sigue disponible?' });

    const creado: Comentario = {
      id: 1,
      publicacionId: 7,
      autorId: 'a-1',
      texto: '¿Sigue disponible?',
      fechaCreacion: '2026-12-03T10:00:00',
    };
    req.flush(creado);
    await fixture.whenStable();

    expect(recibidos).toEqual([creado]);
    expect(host.querySelector<HTMLTextAreaElement>('#comentario-texto')!.value).toBe('');
    expect(host.querySelector('[role="status"]')?.textContent).toContain('Comentario publicado');
  });

  it('muestra el ProblemDetail si el servicio rechaza el comentario', async () => {
    const { fixture, host, escribir, enviar } = crear();

    escribir('Hola');
    enviar();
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
