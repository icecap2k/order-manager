// Tipos que reflejan el JSON de la API Java (OrderResponse, LineResponse, MoneyResponse, RiskResponse).
export interface Money {
  amount: number;
  currency: string;
}

export interface OrderLine {
  productId: string;
  quantity: number;
  unitPrice: Money;
  subtotal: Money;
}

export type OrderStatus = 'CREATED' | 'CONFIRMED' | 'SHIPPED' | 'CANCELLED';

export interface Order {
  id: string;
  currency: string;
  status: OrderStatus;
  lines: OrderLine[];
  total: Money;
}

export interface AddLineRequest {
  productId: string;
  quantity: number;
  unitPrice: number;
  currency: string;
}

export type RiskLevel = 'LOW' | 'MEDIUM' | 'HIGH';

export interface Risk {
  score: number;
  level: RiskLevel;
  reasons: string[];
}
