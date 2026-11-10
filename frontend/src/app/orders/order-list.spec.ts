import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { OrderList } from './order-list';
import { OrdersApi } from './orders.api';
import { anOrder, lineOf } from './testing';

describe('OrderList', () => {
  const api = { list: vi.fn(), create: vi.fn() };

  beforeEach(() => {
    vi.resetAllMocks();
    TestBed.configureTestingModule({
      imports: [OrderList],
      providers: [provideRouter([]), { provide: OrdersApi, useValue: api }],
    });
  });

  async function render() {
    const fixture = TestBed.createComponent(OrderList);
    await fixture.whenStable();
    return { fixture, el: fixture.nativeElement as HTMLElement };
  }

  it('shows a message when there are no orders', async () => {
    api.list.mockReturnValue(of([]));
    const { el } = await render();
    expect(el.textContent).toContain('No hay pedidos todavía.');
  });

  it('renders one row per order with status and total', async () => {
    api.list.mockReturnValue(
      of([anOrder({ lines: [lineOf('a', 2, 10)], total: { amount: 20, currency: 'EUR' }, status: 'CONFIRMED' })]),
    );
    const { el } = await render();
    const cells = el.querySelectorAll('tbody tr td');
    expect(el.querySelectorAll('tbody tr').length).toBe(1);
    expect(cells[1].textContent).toContain('CONFIRMED');
    expect(cells[2].textContent).toContain('1');
    expect(cells[3].textContent).toContain('20.00 EUR');
  });

  it('shows the error when the list cannot be loaded', async () => {
    api.list.mockReturnValue(throwError(() => new Error('down')));
    const { el } = await render();
    expect(el.querySelector('[role=alert]')?.textContent).toContain('Error inesperado.');
  });

  it('disables the create button for an invalid currency', async () => {
    api.list.mockReturnValue(of([]));
    const { fixture, el } = await render();
    const input = el.querySelector('input') as HTMLInputElement;
    input.value = 'euro';
    input.dispatchEvent(new Event('input'));
    await fixture.whenStable();
    expect((el.querySelector('button') as HTMLButtonElement).disabled).toBe(true);
  });

  it('creates the order and navigates to its detail', async () => {
    api.list.mockReturnValue(of([]));
    const created = anOrder();
    api.create.mockReturnValue(of(created));
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    const { el } = await render();

    (el.querySelector('button') as HTMLButtonElement).click();

    expect(api.create).toHaveBeenCalledWith('EUR');
    expect(navigate).toHaveBeenCalledWith(['/orders', created.id]);
  });
});
