import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { problemDetailInterceptor } from '../../core/api/problem-detail.interceptor';
import { AuthStore } from '../../core/auth/auth.store';
import { KeycloakDePrueba, proveerKeycloak } from '../../core/auth/sesion-de-prueba';
import { CarteleraPage } from './cartelera.page';

describe('CarteleraPage', () => {
  let backend: HttpTestingController;

  /** Arma el módulo con una sesión del rol dado (HU-08): por defecto, un autor. */
  async function configurar(roles: string[]): Promise<void> {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      imports: [CarteleraPage],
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

  function anuncio(id: number) {
    return {
      id,
      titulo: `Anuncio ${id}`,
      categoria: 'GENERAL',
      autorId: 'a-1',
      fechaCreacion: '2026-12-01T08:00:00',
    };
  }

  function botonCargarMas(host: HTMLElement): HTMLButtonElement | undefined {
    return Array.from(host.querySelectorAll('button')).find((b) =>
      b.textContent?.includes('Cargar más'),
    );
  }

  it('muestra "Cargar más" mientras haya cursor y agrega la página siguiente', async () => {
    const fixture = TestBed.createComponent(CarteleraPage);
    const host = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();

    backend
      .expectOne('/api/publicaciones')
      .flush({ elementos: [anuncio(3), anuncio(2)], siguienteCursor: 'c-1' });
    await fixture.whenStable();
    expect(host.querySelectorAll('li').length).toBe(2);

    botonCargarMas(host)!.click();
    backend
      .expectOne('/api/publicaciones?cursor=c-1')
      .flush({ elementos: [anuncio(1)], siguienteCursor: null });
    await fixture.whenStable();

    expect(host.querySelectorAll('li').length).toBe(3);
    expect(botonCargarMas(host)).toBeUndefined();
  });

  it('muestra el detalle del ProblemDetail si la primera carga falla', async () => {
    const fixture = TestBed.createComponent(CarteleraPage);
    fixture.detectChanges();

    backend
      .expectOne('/api/publicaciones')
      .flush(
        { title: 'Service Unavailable', status: 503, detail: 'Intente más tarde' },
        { status: 503, statusText: 'Service Unavailable' },
      );
    await fixture.whenStable();

    expect((fixture.nativeElement as HTMLElement).querySelector('[role="alert"]')?.textContent).toContain(
      'Intente más tarde',
    );
  });

  it('el autor ve el formulario para publicar', async () => {
    const fixture = TestBed.createComponent(CarteleraPage);
    fixture.detectChanges();
    backend.expectOne('/api/publicaciones').flush({ elementos: [], siguienteCursor: null });
    await fixture.whenStable();

    expect((fixture.nativeElement as HTMLElement).querySelector('app-formulario-publicacion')).not.toBeNull();
  });

  it('el moderador ve la cartelera sin el formulario para publicar', async () => {
    await configurar(['moderador']);
    const fixture = TestBed.createComponent(CarteleraPage);
    fixture.detectChanges();
    backend.expectOne('/api/publicaciones').flush({ elementos: [anuncio(1)], siguienteCursor: null });
    await fixture.whenStable();

    const host = fixture.nativeElement as HTMLElement;
    expect(host.querySelectorAll('li').length).toBe(1);
    expect(host.querySelector('app-formulario-publicacion')).toBeNull();
  });
});
