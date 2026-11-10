import { Order } from './order.model';

export function anOrder(overrides: Partial<Order> = {}): Order {
  return {
    id: '11111111-2222-3333-4444-555555555555',
    currency: 'EUR',
    status: 'CREATED',
    lines: [],
    total: { amount: 0, currency: 'EUR' },
    ...overrides,
  };
}

export const lineOf = (productId: string, quantity: number, price: number) => ({
  productId,
  quantity,
  unitPrice: { amount: price, currency: 'EUR' },
  subtotal: { amount: price * quantity, currency: 'EUR' },
});
