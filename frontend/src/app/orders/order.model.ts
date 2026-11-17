import type { components } from '../api/schema';

// Tipos derivados del contrato OpenAPI (contract/openapi.json). Regenerar con `npm run gen:api`.
type Schemas = components['schemas'];

export type Money = Schemas['MoneyResponse'];
export type OrderLine = Schemas['LineResponse'];
export type Order = Schemas['OrderResponse'];
export type OrderStatus = Order['status'];
export type Risk = Schemas['RiskResponse'];
export type RiskLevel = Risk['level'];
export type AddLineRequest = Schemas['AddLineRequest'];
