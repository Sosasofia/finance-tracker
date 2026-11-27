export interface CreditCard {
  id: string;
  bankName: string;
  network: string;
  alias?: string;
  lastFourDigits: string;
  creditLimit: number;
  active?: boolean;
  isActive?: boolean;
  syncStatus?: 'NotRequired' | 'Pending' | 'Synced' | 'Failed';
  syncError?: string | null;
  closingDay?: number;
  dueDay?: number;
  currentStatement?: {
    totalAmount: number;
    minimumPayment: number;
    closingDate: string;
    dueDate: string;
    status: string;
  };
}

export interface CreateCreditCardRequest {
  bankName: string;
  network: string;
  alias?: string;
  lastFourDigits: string;
  creditLimit: number;
  closingDay?: number;
  dueDay?: number;
}
