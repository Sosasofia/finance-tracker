export interface CreditCard {
  id: string;
  bankName: string;
  network: string;
  alias?: string;
  lastFourDigits: string;
  creditLimit: number;
  isActive: boolean;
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
