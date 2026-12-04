import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { CarteleraPage } from '../features/cartelera/cartelera.page';
import { ContadorPublicaciones } from './contador-publicaciones';

describe('ContadorPublicaciones y CarteleraPage comparten el estado', () => {
  it('el contador refleja lo que cargó la página de cartelera', async () => {
    TestBed.configureTestingModule({
      imports: [ContadorPublicaciones, CarteleraPage],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    const backend = TestBed.inject(HttpTestingController);
    const contador = TestBed.createComponent(ContadorPublicaciones);
    const pagina = TestBed.createComponent(CarteleraPage);

    pagina.detectChanges();
    backend
      .expectOne('/api/publicaciones')
      .flush({
        elementos: [
          {
            id: 1,
            titulo: 'Vendo bicicleta',
            categoria: 'COMPRA_VENTA',
            autorId: 'a-1',
            fechaCreacion: '2026-11-23T10:00:00',
          },
        ],
        siguienteCursor: null,
      });
    await contador.whenStable();
    await pagina.whenStable();

    expect((contador.nativeElement as HTMLElement).textContent?.trim()).toBe('1 publicaciones');
    expect((pagina.nativeElement as HTMLElement).textContent).not.toContain('No hay publicaciones');
    backend.verify();
  });
});
