import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { problemDetailInterceptor } from '../../core/api/problem-detail.interceptor';
import { PublicacionResumen } from '../../core/api/publicaciones.api';
import { CarteleraStore } from '../../core/estado/cartelera.store';
import { FormularioEdicionPublicacion } from './formulario-edicion-publicacion';

@Component({
  selector: 'app-host-edicion-test',
  imports: [FormularioEdicionPublicacion],
  template: `
    <app-formulario-edicion-publicacion
      [publicacion]="pub"
      (guardado)="guardadoCount = guardadoCount + 1"
      (cancelar)="canceladoCount = canceladoCount + 1"
    />
  `,
})
class HostEdicionTest {
  pub: PublicacionResumen = {
    id: 42,
    titulo: 'Título original',
    cuerpo: 'Cuerpo original',
    categoria: 'GENERAL',
    autorId: '11111111-1111-1111-1111-111111111111',
    fechaCreacion: '2026-12-01T10:00:00',
  };
  guardadoCount = 0;
  canceladoCount = 0;
}

describe('FormularioEdicionPublicacion', () => {
  let httpMock: HttpTestingController;
  let store: CarteleraStore;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [HostEdicionTest],
      providers: [
        provideHttpClient(withInterceptors([problemDetailInterceptor])),
        provideHttpClientTesting(),
      ],
    }).compileComponents();

    httpMock = TestBed.inject(HttpTestingController);
    store = TestBed.inject(CarteleraStore);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('envía PUT /api/publicaciones/{id}, actualiza el store y emite guardado', () => {
    const fixture = TestBed.createComponent(HostEdicionTest);
    store.agregar({
      id: 42,
      titulo: 'Título original',
      cuerpo: 'Cuerpo original',
      categoria: 'GENERAL',
      autorId: '11111111-1111-1111-1111-111111111111',
      estado: 'VISIBLE',
      fechaCreacion: '2026-12-01T10:00:00',
    });
    fixture.detectChanges();

    const el: HTMLElement = fixture.nativeElement;
    const inputTitulo = el.querySelector<HTMLInputElement>('#edit-pub-titulo')!;
    const textareaCuerpo = el.querySelector<HTMLTextAreaElement>('#edit-pub-cuerpo')!;
    const selectCategoria = el.querySelector<HTMLSelectElement>('#edit-pub-categoria')!;

    expect(inputTitulo.value).toBe('Título original');

    inputTitulo.value = 'Título corregido';
    inputTitulo.dispatchEvent(new Event('input'));
    textareaCuerpo.value = 'Cuerpo corregido';
    textareaCuerpo.dispatchEvent(new Event('input'));
    selectCategoria.value = 'ACADEMICO';
    selectCategoria.dispatchEvent(new Event('change'));
    fixture.detectChanges();

    el.querySelector<HTMLFormElement>('form')!.dispatchEvent(new Event('submit'));

    const req = httpMock.expectOne('/api/publicaciones/42');
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toEqual({
      titulo: 'Título corregido',
      cuerpo: 'Cuerpo corregido',
      categoria: 'ACADEMICO',
    });

    req.flush({
      id: 42,
      titulo: 'Título corregido',
      cuerpo: 'Cuerpo corregido',
      categoria: 'ACADEMICO',
      autorId: '11111111-1111-1111-1111-111111111111',
      estado: 'VISIBLE',
      fechaCreacion: '2026-12-01T10:00:00',
    });

    fixture.detectChanges();
    expect(store.publicaciones()[0].titulo).toBe('Título corregido');
    expect(fixture.componentInstance.guardadoCount).toBe(1);
  });

  it('no envía petición si título o cuerpo quedan en blanco', () => {
    const fixture = TestBed.createComponent(HostEdicionTest);
    fixture.detectChanges();

    const el: HTMLElement = fixture.nativeElement;
    const inputTitulo = el.querySelector<HTMLInputElement>('#edit-pub-titulo')!;
    inputTitulo.value = '   ';
    inputTitulo.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    el.querySelector<HTMLFormElement>('form')!.dispatchEvent(new Event('submit'));
    fixture.detectChanges();

    httpMock.expectNone('/api/publicaciones/42');
    expect(el.textContent).toContain('El título es obligatorio');
  });

  it('muestra el mensaje de error cuando el servidor responde 403', () => {
    const fixture = TestBed.createComponent(HostEdicionTest);
    fixture.detectChanges();

    const el: HTMLElement = fixture.nativeElement;
    el.querySelector<HTMLFormElement>('form')!.dispatchEvent(new Event('submit'));

    const req = httpMock.expectOne('/api/publicaciones/42');
    req.flush(
      {
        title: 'Forbidden',
        status: 403,
        detail: 'No tienes permiso para editar la publicación con id 42.',
      },
      { status: 403, statusText: 'Forbidden' },
    );

    fixture.detectChanges();
    expect(el.querySelector('[role="alert"]')?.textContent).toContain(
      'No tienes permiso para editar la publicación con id 42.',
    );
  });
});
