import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { problemDetailInterceptor } from '../../core/api/problem-detail.interceptor';
import { CarteleraStore } from '../../core/estado/cartelera.store';
import { FormularioPublicacion } from './formulario-publicacion';

describe('FormularioPublicacion', () => {
  let backend: HttpTestingController;
  let store: CarteleraStore;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [FormularioPublicacion],
      providers: [
        provideHttpClient(withInterceptors([problemDetailInterceptor])),
        provideHttpClientTesting(),
      ],
    }).compileComponents();

    backend = TestBed.inject(HttpTestingController);
    store = TestBed.inject(CarteleraStore);
  });

  afterEach(() => backend.verify());

  it('no envía la petición si el título está vacío', () => {
    const fixture = TestBed.createComponent(FormularioPublicacion);
    fixture.detectChanges();

    const form = (fixture.nativeElement as HTMLElement).querySelector('form')!;
    form.dispatchEvent(new Event('submit'));
    fixture.detectChanges();

    backend.expectNone('/api/publicaciones');
    expect(store.total()).toBe(0);
  });

  it('envía título, cuerpo y categoría sin autorId y agrega el anuncio al store', () => {
    const fixture = TestBed.createComponent(FormularioPublicacion);
    fixture.detectChanges();

    const host = fixture.nativeElement as HTMLElement;
    const inputTitulo = host.querySelector<HTMLInputElement>('#pub-titulo')!;
    const selectCategoria = host.querySelector<HTMLSelectElement>('#pub-categoria')!;
    const textareaCuerpo = host.querySelector<HTMLTextAreaElement>('#pub-cuerpo')!;

    inputTitulo.value = 'Monitor 24 pulgadas';
    inputTitulo.dispatchEvent(new Event('input'));
    selectCategoria.value = 'COMPRA_VENTA';
    selectCategoria.dispatchEvent(new Event('change'));
    textareaCuerpo.value = 'En perfecto estado';
    textareaCuerpo.dispatchEvent(new Event('input'));

    host.querySelector('form')!.dispatchEvent(new Event('submit'));

    const req = backend.expectOne('/api/publicaciones');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({
      titulo: 'Monitor 24 pulgadas',
      cuerpo: 'En perfecto estado',
      categoria: 'COMPRA_VENTA',
    });
    expect('autorId' in req.request.body).toBe(false);

    req.flush({
      id: 1,
      titulo: 'Monitor 24 pulgadas',
      cuerpo: 'En perfecto estado',
      categoria: 'COMPRA_VENTA',
      autorId: '3f2b8c1e-7a4d-4e1b-9c55-0d8f6a2b1c3e',
      estado: 'VISIBLE',
      fechaCreacion: '2026-12-02T19:00:00',
    });

    fixture.detectChanges();
    expect(store.total()).toBe(1);
    expect(host.querySelector('[role="status"]')?.textContent).toContain('publicado');
  });

  it('muestra el ProblemDetail cuando el backend responde 400', () => {
    const fixture = TestBed.createComponent(FormularioPublicacion);
    fixture.detectChanges();

    const host = fixture.nativeElement as HTMLElement;
    const inputTitulo = host.querySelector<HTMLInputElement>('#pub-titulo')!;
    const textareaCuerpo = host.querySelector<HTMLTextAreaElement>('#pub-cuerpo')!;

    inputTitulo.value = 'Anuncio';
    inputTitulo.dispatchEvent(new Event('input'));
    textareaCuerpo.value = 'Cuerpo';
    textareaCuerpo.dispatchEvent(new Event('input'));

    host.querySelector('form')!.dispatchEvent(new Event('submit'));

    backend.expectOne('/api/publicaciones').flush(
      {
        title: 'Bad Request',
        status: 400,
        detail: "La categoría 'INVALIDA' no existe.",
      },
      { status: 400, statusText: 'Bad Request' },
    );

    fixture.detectChanges();
    expect(host.querySelector('[role="alert"]')?.textContent).toContain(
      "La categoría 'INVALIDA' no existe.",
    );
  });
});