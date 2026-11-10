import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { HttpErrorResponse } from '@angular/common/http';
import { OrderDetail } from './order-detail';
import { Order } from './order.model';
import { OrdersApi } from './orders.api';
import { anOrder, lineOf } from './testing';

describe('OrderDetail', () => {
  const api = { get: vi.fn(), addLine: vi.fn(), confirm: vi.fn(), cancel: vi.fn(), risk: vi.fn() };

  beforeEach(() => {
    vi.resetAllMocks();
    TestBed.configureTestingModule({
      imports: [OrderDetail],
      providers: [
        provideRouter([]),
        { provide: OrdersApi, useValue: api },
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: new Map([['id', 'abc']]) } } },
      ],
    });
  });

  async function render(order: Order) {
    api.get.mockReturnValue(of(order));
    const fixture = TestBed.createComponent(OrderDetail);
    await fixture.whenStable();
    const el = fixture.nativeElement as HTMLElement;
    const button = (text: string) =>
      [...el.querySelectorAll('button')].find((b) => b.textContent?.includes(text)) as HTMLButtonElement | undefined;
    return { fixture, el, button };
  }

  it('loads the order by the id in the route', async () => {
    await render(anOrder());
    expect(api.get).toHaveBeenCalledWith('abc');
  });

  it('lists the lines and the total', async () => {
    const { el } = await render(
      anOrder({ lines: [lineOf('sku-1', 2, 5)], total: { amount: 10, currency: 'EUR' } }),
    );
    expect(el.querySelectorAll('tbody tr').length).toBe(1);
    expect(el.querySelector('tfoot')?.textContent).toContain('10.00 EUR');
  });

  it('cannot confirm an empty order', async () => {
    const { button } = await render(anOrder());
    expect(button('Confirmar')?.disabled).toBe(true);
  });

  it('hides editing and confirming once the order is confirmed, but still allows cancelling', async () => {
    const { el, button } = await render(anOrder({ status: 'CONFIRMED', lines: [lineOf('a', 1, 1)] }));
    expect(el.querySelector('form')).toBeNull();
    expect(button('Confirmar')).toBeUndefined();
    expect(button('Cancelar')).toBeDefined();
  });

  it('offers no cancel for a cancelled order', async () => {
    const { button } = await render(anOrder({ status: 'CANCELLED' }));
    expect(button('Cancelar')).toBeUndefined();
  });

  it('keeps the add-line button disabled while the form is invalid', async () => {
    const { button } = await render(anOrder());
    expect(button('Añadir')?.disabled).toBe(true);
  });

  it('sends the line with the order currency and shows the updated order', async () => {
    const { fixture, el, button } = await render(anOrder());
    api.addLine.mockReturnValue(
      of(anOrder({ lines: [lineOf('sku-9', 3, 4)], total: { amount: 12, currency: 'EUR' } })),
    );
    const set = (selector: string, value: string) => {
      const input = el.querySelector(selector) as HTMLInputElement;
      input.value = value;
      input.dispatchEvent(new Event('input'));
    };
    set('[formControlName=productId]', 'sku-9');
    set('[formControlName=quantity]', '3');
    set('[formControlName=unitPrice]', '4');
    await fixture.whenStable();

    button('Añadir')!.click();
    await fixture.whenStable();

    expect(api.addLine).toHaveBeenCalledWith('abc', { productId: 'sku-9', quantity: 3, unitPrice: 4, currency: 'EUR' });
    expect(el.querySelector('tbody')?.textContent).toContain('sku-9');
  });

  it('shows the business error returned by the API when confirming fails', async () => {
    const { fixture, el, button } = await render(anOrder({ lines: [lineOf('a', 1, 1)] }));
    api.confirm.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 409, error: { detail: 'order not editable' } })),
    );
    button('Confirmar')!.click();
    await fixture.whenStable();
    expect(el.querySelector('[role=alert]')?.textContent).toContain('order not editable');
  });

  it('shows the risk level returned by the Python service', async () => {
    const { fixture, el, button } = await render(anOrder());
    api.risk.mockReturnValue(of({ score: 70, level: 'HIGH', reasons: ['total >= 10000'] }));
    button('Evaluar riesgo')!.click();
    await fixture.whenStable();
    expect(el.querySelector('.risk')?.textContent).toContain('HIGH');
    expect(el.querySelector('.risk')?.textContent).toContain('70 puntos');
  });

  it('shows the 503 message when the risk service is down', async () => {
    const { fixture, el, button } = await render(anOrder());
    api.risk.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 503, error: { detail: 'the risk service is not responding' } })),
    );
    button('Evaluar riesgo')!.click();
    await fixture.whenStable();
    expect(el.querySelector('[role=alert]')?.textContent).toContain('not responding');
  });
});
